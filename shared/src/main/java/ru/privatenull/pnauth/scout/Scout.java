package ru.privatenull.pnauth.scout;

import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import ru.privatenull.pnauth.storage.AuthMigrationService;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.storage.PasswordHash;

/**
 * Следопыт: сам находит в чужой базе или файлах таблицу аккаунтов и нужные столбцы и говорит, насколько уверен.
 * Только читает. Переносить пароли можно после {@link #test}: проценты значат «похоже», а не «игроки войдут».
 */
public final class Scout {
    /** С этой уверенности столбец берётся без вопросов; ниже {@link #ASK} — не берётся вовсе. */
    public static final int SURE = 90;
    public static final int ASK = 60;
    private static final int SAMPLE = 200;

    /** Найденное поле: столбец, уверенность 0–100 и из чего она сложилась. {@code manual} — указал человек. */
    public record Field(String column, int confidence, String why, boolean manual) {
        public boolean needsConfirm() {
            return !manual && confidence < SURE;
        }
    }

    private final ScoutSource source;
    private final List<ScoutSource.Table> tables;
    private final Map<ScoutRole, Field> fields = new EnumMap<>(ScoutRole.class);
    private ScoutSource.Table table;
    private PasswordRecipe recipe;

    private Scout(ScoutSource source, List<ScoutSource.Table> tables) {
        this.source = source;
        this.tables = tables;
    }

    /** Читает таблицы и выбирает самую похожую на аккаунты. */
    public static Scout look(ScoutAddress address) throws SQLException {
        ScoutSource source = ScoutSource.of(address);
        List<ScoutSource.Table> tables = source.tables(SAMPLE);
        Scout scout = new Scout(source, tables);
        tables.stream().max(Comparator.comparingInt(Scout::tableScore))
            .filter(best -> tableScore(best) > 0).ifPresent(scout::choose);
        return scout;
    }

    public static Scout look(String url, String user, String password) throws SQLException {
        return look(new ScoutAddress(url, user, password));
    }

    public String tableName() {
        return table == null ? "" : table.name();
    }

    public List<String> tableNames() {
        return tables.stream().map(ScoutSource.Table::name).toList();
    }

    public List<String> columns() {
        return table == null ? List.of() : table.columns();
    }

    public Map<ScoutRole, Field> fields() {
        return java.util.Collections.unmodifiableMap(fields);
    }

    public PasswordRecipe recipe() {
        return recipe;
    }

    public void table(String name) {
        choose(tables.stream().filter(entry -> entry.name().equalsIgnoreCase(name)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Нет такой таблицы: " + name)));
    }

    /** Человек указывает столбец сам; {@code -} — поля нет. Проверка паролем после этого нужна заново. */
    public void set(ScoutRole role, String column) {
        if (role == ScoutRole.PASSWORD || role == ScoutRole.SALT || role == ScoutRole.NAME) {
            recipe = null;
        }
        if ("-".equals(column)) {
            fields.remove(role);
            return;
        }
        String real = columns().stream().filter(entry -> entry.equalsIgnoreCase(column)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Нет такого столбца: " + column));
        fields.put(role, new Field(real, 100, "manual", true));
    }

    /** Подбирает способ хеширования по паролю тестового игрока. Пароль нигде не сохраняется. */
    public boolean test(String nick, String testPassword) throws SQLException {
        Field name = fields.get(ScoutRole.NAME);
        Field secret = fields.get(ScoutRole.PASSWORD);
        if (name == null || secret == null) {
            throw new IllegalStateException("Сначала нужны поля name и password");
        }
        Field salt = fields.get(ScoutRole.SALT);
        recipe = null;
        List<Map<String, String>> found = new ArrayList<>();
        source.each(table.name(), row -> {
            if (found.isEmpty() && nick.equalsIgnoreCase(row.get(name.column()))) {
                found.add(row);
            }
        });
        if (found.isEmpty()) {
            throw new IllegalStateException("Игрока " + nick + " нет в таблице " + table.name());
        }
        String stored = found.get(0).get(secret.column());
        String own = salt == null ? null : found.get(0).get(salt.column());
        for (PasswordRecipe candidate : PasswordRecipe.values()) {
            // Соль из своего столбца или из самой строки пароля: пробуем оба варианта.
            if (candidate.matches(testPassword, stored, own) || candidate.matches(testPassword, stored, null)) {
                recipe = candidate;
                return true;
            }
        }
        return false;
    }

    /** Переносить можно, когда есть ник и пароль, способ проверен и все взятые столбцы уверенные. */
    public boolean ready() {
        return fields.containsKey(ScoutRole.NAME) && recipe != null
            && fields.values().stream().noneMatch(Field::needsConfirm);
    }

    /** Перенос обычным переносчиком pnAuth: существующие аккаунты не трогаются, есть пробный прогон и отчёт. */
    public java.util.concurrent.CompletableFuture<Integer> transfer(AuthMigrationService migration, boolean dryRun) {
        if (!ready()) {
            throw new IllegalStateException("Сначала scout test и подтверждение полей");
        }
        PasswordRecipe chosen = recipe;
        Map<ScoutRole, Field> mapping = new LinkedHashMap<>(fields);
        String chosenTable = table.name();
        return migration.migrateRows(reader -> {
            try {
                source.each(chosenTable, row -> reader.accept(() -> record(row, mapping, chosen)));
            } catch (SQLException error) {
                throw new IllegalStateException("Could not read the scouted source", error);
            }
        }, dryRun);
    }

    private static AuthRecord record(Map<String, String> row, Map<ScoutRole, Field> mapping, PasswordRecipe recipe) {
        String nick = text(row, mapping, ScoutRole.NAME);
        if (nick == null || nick.isBlank()) {
            throw new IllegalArgumentException("нет ника");
        }
        String id = text(row, mapping, ScoutRole.UUID);
        java.util.UUID uuid = id != null && id.replace("-", "").matches("[0-9a-fA-F]{32}")
            ? java.util.UUID.fromString(id.replace("-", "").replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5"))
            : java.util.UUID.nameUUIDFromBytes(("OfflinePlayer:" + nick).getBytes(StandardCharsets.UTF_8));
        String stored = text(row, mapping, ScoutRole.PASSWORD);
        PasswordHash hash = recipe.convert(stored, text(row, mapping, ScoutRole.SALT));
        if (hash.hash().isEmpty()) {
            hash = recipe.convert(stored, null);
        }
        String premium = text(row, mapping, ScoutRole.PREMIUM);
        Long registered = moment(text(row, mapping, ScoutRole.REGISTERED_AT));
        return new AuthRecord(uuid, nick.toLowerCase(Locale.ROOT), nick, hash,
            registered != null ? registered : System.currentTimeMillis(), moment(text(row, mapping, ScoutRole.LAST_LOGIN)),
            premium != null && !premium.isBlank() && !premium.matches("(?i)0|false"),
            text(row, mapping, ScoutRole.REGISTERED_IP), text(row, mapping, ScoutRole.LAST_IP), null);
    }

    private static String text(Map<String, String> row, Map<ScoutRole, Field> mapping, ScoutRole role) {
        Field field = mapping.get(role);
        return field == null ? null : row.get(field.column());
    }

    /** Секунды, миллисекунды, дата базы или ISO; непонятное — как будто даты нет. */
    static Long moment(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.trim();
        if (text.matches("\\d{1,13}")) {
            long number = Long.parseLong(text);
            return number == 0 ? null : text.length() <= 10 ? number * 1000 : number;
        }
        try {
            return java.time.OffsetDateTime.parse(text.replace(' ', 'T')).toInstant().toEpochMilli();
        } catch (java.time.format.DateTimeParseException noZone) {
            try {
                return java.time.LocalDateTime.parse(text.replace(' ', 'T'))
                    .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
            } catch (java.time.format.DateTimeParseException unknown) {
                return null;
            }
        }
    }

    private void choose(ScoutSource.Table chosen) {
        table = chosen;
        recipe = null;
        fields.clear();
        fields.putAll(guess(chosen));
    }

    /** Каждому полю — лучший свободный столбец; начинаем с самых важных. */
    private static Map<ScoutRole, Field> guess(ScoutSource.Table table) {
        Map<ScoutRole, Field> result = new EnumMap<>(ScoutRole.class);
        List<String> taken = new ArrayList<>();
        for (ScoutRole role : ScoutRole.values()) {
            Field best = null;
            for (String column : table.columns()) {
                if (taken.contains(column)) {
                    continue;
                }
                List<String> values = table.values(column);
                boolean unique = values.stream().distinct().count() == values.size();
                ScoutScoring.Score score = ScoutScoring.score(role, column, values, unique);
                // Без намёка в названии берём только ник, UUID и пароль: даты и IP по содержимому не различить.
                boolean hinted = score.name() > 0 || role == ScoutRole.NAME || role == ScoutRole.UUID || role == ScoutRole.PASSWORD;
                if (hinted && score.total() >= ASK && (best == null || score.total() > best.confidence())) {
                    best = new Field(column, score.total(),
                        "name " + score.name() + "/40 · values " + score.values() + "/50 (" + score.seen() + ") · traits "
                            + score.traits() + "/10", false);
                }
            }
            if (best != null) {
                result.put(role, best);
                taken.add(best.column());
            }
        }
        return result;
    }

    private static int tableScore(ScoutSource.Table table) {
        Map<ScoutRole, Field> found = guess(table);
        Field name = found.get(ScoutRole.NAME);
        Field secret = found.get(ScoutRole.PASSWORD);
        if (name == null || secret == null) {
            return 0;
        }
        return name.confidence() + secret.confidence() + found.size();
    }
}
