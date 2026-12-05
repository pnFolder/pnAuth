package ru.privatenull.pnauth.storage;

import ru.privatenull.pnauth.security.password.HashAlgorithm;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import ru.privatenull.pnauth.api.DialogPreference;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Резервные копии базы pnAuth в файлах {@code backups/pnauth-<дата>.json.gz}: аккаунты с хешами паролей,
 * 2FA (секрет зашифрован ключом {@code totp.key}), резервные коды и данные дополнений (привязки ботов).
 *
 * <p>Копия не зависит от типа базы: её можно снять с SQLite и вернуть в MySQL. Восстановление только
 * добавляет то, чего в базе нет, и ничего не перезаписывает — так случайно удалённый аккаунт возвращается,
 * а свежие пароли остаются.
 */
public class AuthBackupService {
    public static final String PREFIX = "pnauth-";
    public static final String SUFFIX = ".json.gz";
    private static final int FORMAT = 1;
    private static final Pattern NAME = Pattern.compile("pnauth-[0-9A-Za-z_.-]+\\.json\\.gz");
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")
        .withZone(ZoneId.systemDefault());

    /** Готовая копия. */
    public record Backup(String name, Instant createdAt, long size, int accounts) {
    }

    /** Итог восстановления. */
    public record Restored(int accounts, int skipped, int addonRows) {
    }

    private final ObjectMapper json = new ObjectMapper();
    private final AuthRepository repository;
    private final Path folder;
    private final Clock clock;
    private final Executor executor;

    public AuthBackupService(AuthRepository repository, Path folder, Clock clock, Executor executor) {
        this.repository = repository;
        this.folder = folder;
        this.clock = clock != null ? clock : Clock.systemUTC();
        this.executor = executor;
    }

    public Path folder() {
        return folder;
    }

    public CompletableFuture<Backup> create() {
        return CompletableFuture.supplyAsync(this::createNow, executor);
    }

    /** Копия с пометкой, зачем она сделана. */
    public CompletableFuture<Backup> create(String comment) {
        return CompletableFuture.supplyAsync(() -> createNow(comment), executor);
    }

    /** Что лежит внутри копии. */
    public record Details(String name, Instant createdAt, long size, int accounts, int addonRows, String comment) {
    }

    public CompletableFuture<Details> info(String name) {
        return CompletableFuture.supplyAsync(() -> {
            Path file = resolve(name);
            JsonNode root = read(file, name);
            try {
                return new Details(file.getFileName().toString(), Instant.ofEpochMilli(root.path("created-at").asLong()),
                    Files.size(file), root.path("accounts").size(), root.path("addon-data").size(), root.path("comment").asText(""));
            } catch (IOException error) {
                throw new UncheckedIOException("Could not read backup " + name, error);
            }
        }, executor);
    }

    /**
     * Восстановление с заменой: совпадающие аккаунты и данные берутся из копии. Перед этим делается
     * копия текущей базы, чтобы замену можно было отменить.
     */
    public CompletableFuture<Restored> restoreOver(String name) {
        return CompletableFuture.supplyAsync(() -> {
            resolve(name);
            createNow("before restore --force " + name);
            return restoreNow(name, true);
        }, executor);
    }

    public CompletableFuture<List<Backup>> list() {
        return CompletableFuture.supplyAsync(this::listNow, executor);
    }

    public CompletableFuture<Restored> restore(String name) {
        return CompletableFuture.supplyAsync(() -> restoreNow(name), executor);
    }

    /** Удаляет старые копии, оставляя {@code keep} самых новых. */
    public CompletableFuture<Integer> prune(int keep) {
        return CompletableFuture.supplyAsync(() -> pruneNow(keep), executor);
    }

    Backup createNow() {
        return createNow("");
    }

    private Backup createNow(String comment) {
        Instant now = clock.instant();
        ObjectNode root = json.createObjectNode().put("format", FORMAT).put("created-at", now.toEpochMilli());
        if (comment != null && !comment.isBlank()) {
            root.put("comment", comment.strip());
        }
        ArrayNode accounts = root.putArray("accounts");
        List<AuthRecord> records = repository.findAll();
        for (AuthRecord record : records) {
            ObjectNode node = accounts.addObject()
                .put("uuid", record.uniqueId().toString())
                .put("username", record.username())
                .put("real-name", record.realName())
                .put("algorithm", record.passwordHash().algorithm().name())
                .put("salt", record.passwordHash().salt())
                .put("hash", record.passwordHash().hash())
                .put("iterations", record.passwordHash().iterations())
                .put("registered-at", record.registeredAt())
                .put("premium", record.premium())
                .put("registered-ip", record.registeredIp())
                .put("last-ip", record.lastIp())
                .put("totp-secret", record.totpSecret())
                .put("dialog-preference", record.dialogPreference().name());
            if (record.lastLoginAt() != null) {
                node.put("last-login-at", record.lastLoginAt());
            }
        }
        ObjectNode codes = root.putObject("recovery-codes");
        for (Map.Entry<UUID, List<String>> entry : repository.findAllRecoveryCodes().entrySet()) {
            ArrayNode list = codes.putArray(entry.getKey().toString());
            entry.getValue().forEach(list::add);
        }
        ArrayNode addon = root.putArray("addon-data");
        for (AuthRepository.AddonRow row : repository.findAllAddonData()) {
            ObjectNode node = addon.addObject()
                .put("namespace", row.namespace())
                .put("owner", row.owner())
                .put("key", row.key())
                .put("value", row.value())
                .put("updated-at", row.updatedAt());
            if (row.expiresAt() != null) {
                node.put("expires-at", row.expiresAt());
            }
        }
        try {
            Files.createDirectories(folder);
            String name = PREFIX + FILE_TIME.format(now) + SUFFIX;
            Path target = folder.resolve(name);
            for (int i = 2; Files.exists(target); i++) {
                name = PREFIX + FILE_TIME.format(now) + "-" + i + SUFFIX;
                target = folder.resolve(name);
            }
            Path temporary = Files.createTempFile(folder, ".pnauth-", ".tmp");
            try {
                try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(temporary))) {
                    json.writeValue(out, root);
                }
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporary);
            }
            return new Backup(name, now, Files.size(target), records.size());
        } catch (IOException error) {
            throw new UncheckedIOException("Could not write backup", error);
        }
    }

    List<Backup> listNow() {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            List<Backup> result = new ArrayList<>();
            for (Path file : files.filter(path -> NAME.matcher(path.getFileName().toString()).matches()).toList()) {
                result.add(new Backup(file.getFileName().toString(), Files.getLastModifiedTime(file).toInstant(),
                    Files.size(file), -1));
            }
            result.sort(Comparator.comparing(Backup::createdAt).thenComparing(Backup::name).reversed());
            return result;
        } catch (IOException error) {
            throw new UncheckedIOException("Could not list backups", error);
        }
    }

    private JsonNode read(Path file, String name) {
        try (InputStream in = new GZIPInputStream(Files.newInputStream(file))) {
            return json.readTree(in);
        } catch (IOException error) {
            throw new UncheckedIOException("Could not read backup " + name, error);
        }
    }

    Restored restoreNow(String name) {
        return restoreNow(name, false);
    }

    private Restored restoreNow(String name, boolean overwrite) {
        JsonNode root = read(resolve(name), name);
        if (root.path("format").asInt() != FORMAT) {
            throw new IllegalArgumentException("Unsupported backup format in " + name);
        }
        int restored = 0;
        int skipped = 0;
        JsonNode codes = root.path("recovery-codes");
        for (JsonNode node : root.path("accounts")) {
            UUID uniqueId = UUID.fromString(node.path("uuid").asText());
            String username = node.path("username").asText();
            Optional<AuthRecord> sameId = repository.findByUniqueId(uniqueId);
            Optional<AuthRecord> sameName = repository.findByUsername(username);
            if (!overwrite && (sameId.isPresent() || sameName.isPresent())) {
                skipped++;
                continue;
            }
            AuthRecord record = new AuthRecord(
                uniqueId,
                username,
                node.path("real-name").asText(username),
                new PasswordHash(HashAlgorithm.fromStored(node.path("algorithm").asText()), node.path("salt").asText(""),
                    node.path("hash").asText(), node.path("iterations").asInt()),
                node.path("registered-at").asLong(),
                node.hasNonNull("last-login-at") ? node.path("last-login-at").asLong() : null,
                node.path("premium").asBoolean(false),
                text(node, "registered-ip"),
                text(node, "last-ip"),
                text(node, "totp-secret"),
                preference(node.path("dialog-preference").asText("AUTO"))
            );
            // Удаляем только когда запись из копии уже разобрана без ошибок.
            sameId.ifPresent(old -> repository.deleteByUniqueId(old.uniqueId()));
            sameName.filter(old -> !old.uniqueId().equals(uniqueId))
                .ifPresent(old -> repository.deleteByUniqueId(old.uniqueId()));
            if (!repository.create(record)) {
                skipped++;
                continue;
            }
            for (JsonNode code : codes.path(uniqueId.toString())) {
                repository.addRecoveryCode(uniqueId, code.asText());
            }
            restored++;
        }
        int addonRows = 0;
        long now = clock.millis();
        for (JsonNode node : root.path("addon-data")) {
            String namespace = node.path("namespace").asText();
            String owner = node.path("owner").asText();
            String key = node.path("key").asText();
            Long expiresAt = node.hasNonNull("expires-at") ? node.path("expires-at").asLong() : null;
            if (expiresAt != null && expiresAt <= now) {
                continue;
            }
            if (!overwrite && repository.findAddonData(namespace, owner, key, now).isPresent()) {
                continue;
            }
            repository.putAddonData(namespace, owner, key, node.path("value").asText(), expiresAt,
                node.path("updated-at").asLong(now));
            addonRows++;
        }
        return new Restored(restored, skipped, addonRows);
    }

    int pruneNow(int keep) {
        List<Backup> all = listNow();
        int removed = 0;
        for (int i = Math.max(1, keep); i < all.size(); i++) {
            try {
                Files.deleteIfExists(folder.resolve(all.get(i).name()));
                removed++;
            } catch (IOException ignored) {
                // занятый файл удалим в следующий раз
            }
        }
        return removed;
    }

    /** Только файлы копий из своей папки: никаких путей вида {@code ../}. */
    private Path resolve(String name) {
        String file = name.endsWith(SUFFIX) ? name : name + SUFFIX;
        if (!NAME.matcher(file).matches()) {
            throw new IllegalArgumentException("Unknown backup " + name);
        }
        Path path = folder.resolve(file).normalize();
        if (!path.startsWith(folder.normalize()) || !Files.isRegularFile(path)) {
            throw new IllegalArgumentException("Unknown backup " + name);
        }
        return path;
    }

    private static String text(JsonNode node, String field) {
        return node.hasNonNull(field) ? node.path(field).asText() : null;
    }

    private static DialogPreference preference(String value) {
        try {
            return DialogPreference.valueOf(value);
        } catch (IllegalArgumentException ignored) {
            return DialogPreference.AUTO;
        }
    }
}
