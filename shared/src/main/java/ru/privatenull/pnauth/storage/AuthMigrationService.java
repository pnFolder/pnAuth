package ru.privatenull.pnauth.storage;

import ru.privatenull.pnauth.libs.Libraries;
import ru.privatenull.pnauth.security.password.HashAlgorithm;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Imports common auth schemas without depending on the source plugin. */
public class AuthMigrationService implements AutoCloseable {

    private final AuthRepository target;
    private final Function<Supplier<Integer>, CompletableFuture<Integer>> submitWork;
    private final ExecutorService executor;
    private final Set<CompletableFuture<Integer>> pending = ConcurrentHashMap.newKeySet();

    public AuthMigrationService(AuthRepository target) {
        this(target, null, null);
    }

    public AuthMigrationService(AuthRepository target, ExecutorService providedExecutor) {
        this(target, providedExecutor, null);
    }

    public AuthMigrationService(
            AuthRepository target,
            Function<Supplier<Integer>, CompletableFuture<Integer>> submitWork
    ) {
        this(target, null, submitWork);
    }

    public AuthMigrationService(
            AuthRepository target,
            ExecutorService providedExecutor,
            Function<Supplier<Integer>, CompletableFuture<Integer>> submitWork
    ) {
        this.target = target;
        this.submitWork = submitWork;
        if (submitWork == null) {
            this.executor = providedExecutor != null ? providedExecutor : Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "pnauth-migration");
                thread.setDaemon(true);
                return thread;
            });
        } else {
            this.executor = null;
        }
    }

    /**
     * Что получилось. {@code imported} — перенесены (в пробном прогоне: были бы перенесены), {@code existing} —
     * такой аккаунт уже есть и не тронут, {@code noPassword} — перенесены без пароля (ники), {@code failed} —
     * строки, которые прочитать не удалось.
     */
    public record Report(int imported, int existing, List<String> noPassword, List<String> failed) {
    }

    private volatile Report lastReport = new Report(0, 0, List.of(), List.of());

    public Report lastReport() {
        return lastReport;
    }

    public CompletableFuture<Integer> migrate(Source source, String jdbcUrl, String username, String password) {
        return migrate(source, jdbcUrl, username, password, false);
    }

    /** {@code dryRun} — только прочитать и посчитать, ничего не записывая. */
    public CompletableFuture<Integer> migrate(Source source, String jdbcUrl, String username, String password, boolean dryRun) {
        return migrate(source.query(), source::read, jdbcUrl, username, password, dryRun);
    }

    /** Как из строки чужой таблицы получить аккаунт. */
    @FunctionalInterface
    public interface RowReader {
        AuthRecord read(ResultSet row) throws SQLException;
    }

    /** Перенос по своему запросу и разбору строки: так переносит Следопыт. */
    public CompletableFuture<Integer> migrate(String query, RowReader reader, String jdbcUrl, String username, String password,
            boolean dryRun) {
        Supplier<Integer> work = () -> run(query, reader, jdbcUrl, username, password, dryRun);
        return submit(work);
    }

    private CompletableFuture<Integer> submit(Supplier<Integer> work) {
        CompletableFuture<Integer> result = submitWork != null
                ? submitWork.apply(work)
                : CompletableFuture.supplyAsync(work, Objects.requireNonNull(executor));
        pending.add(result);
        result.whenComplete((ignored, error) -> pending.remove(result));
        return result;
    }

    /** Строка, которая при чтении может оказаться негодной. */
    @FunctionalInterface
    public interface Row {
        AuthRecord read() throws SQLException;
    }

    /** Перенос из источника не на JDBC: он сам отдаёт строки по одной. */
    public CompletableFuture<Integer> migrateRows(Consumer<Consumer<Row>> rows, boolean dryRun) {
        Supplier<Integer> work = () -> {
            Tally tally = new Tally(dryRun);
            rows.accept(tally::add);
            return tally.finish();
        };
        return submit(work);
    }

    private final class Tally {
        private final boolean dryRun;
        private final List<String> noPassword = new ArrayList<>();
        private final List<String> failed = new ArrayList<>();
        private int migrated;
        private int existing;
        private int row;

        private Tally(boolean dryRun) {
            this.dryRun = dryRun;
        }

        private void add(Row source) {
            row++;
            AuthRecord record;
            try {
                record = source.read();
            } catch (SQLException | RuntimeException broken) {
                // Одна испорченная строка не должна останавливать перенос остальных.
                failed.add("строка " + row + ": " + broken.getMessage());
                return;
            }
            boolean created = dryRun
                ? target.findByUsername(record.username()).isEmpty() && target.findByUniqueId(record.uniqueId()).isEmpty()
                : target.create(record);
            if (!created) {
                existing++;
                return;
            }
            migrated++;
            if (record.passwordHash().hash().isEmpty()) {
                noPassword.add(record.realName());
            }
        }

        private int finish() {
            lastReport = new Report(migrated, existing, List.copyOf(noPassword), List.copyOf(failed));
            return migrated;
        }
    }

    private int run(String query, RowReader reader, String url, String username, String password, boolean dryRun) {
        Tally tally = new Tally(dryRun);
        Libraries.ensureJdbc(url);
        try (Connection conn = (username == null || username.isBlank())
                ? DriverManager.getConnection(url)
                : DriverManager.getConnection(url, username, password != null ? password : "");
             Statement statement = ansiQuotes(conn.createStatement(), url);
             ResultSet result = statement.executeQuery(query)) {
            while (result.next()) {
                tally.add(() -> reader.read(result));
            }
            return tally.finish();
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not migrate authentication database", exception);
        }
    }

    /** Запрос BaronessAuth берёт имена в двойные кавычки: MySQL и MariaDB понимают их только в этом режиме. */
    private static Statement ansiQuotes(Statement statement, String url) throws SQLException {
        if (url.startsWith("jdbc:mysql:") || url.startsWith("jdbc:mariadb:")) {
            statement.execute("SET SESSION sql_mode = CONCAT(@@sql_mode, ',ANSI_QUOTES')");
        }
        return statement;
    }

    @Override
    public void close() {
        for (CompletableFuture<Integer> future : List.copyOf(pending)) {
            future.cancel(false);
        }
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    public enum Source {
        TIAUTH("SELECT username, realName, password, premium, lastIp, regIp, lastLogin, regDate FROM auth_users") {
            @Override
            public AuthRecord read(ResultSet result) throws SQLException {
                return record(
                        result.getString("username"),
                        result.getString("realName"),
                        result.getString("password"),
                        result.getBoolean("premium"),
                        result.getString("regIp"),
                        result.getString("lastIp"),
                        result.getLong("regDate"),
                        result.getLong("lastLogin")
                );
            }
        },
        AUTHME("SELECT username, realname, password, regip, lastlogin, regdate FROM authme") {
            @Override
            public AuthRecord read(ResultSet result) throws SQLException {
                return record(
                        result.getString("username"),
                        result.getString("realname"),
                        result.getString("password"),
                        false,
                        result.getString("regip"),
                        result.getString("regip"),
                        timestamp(result, "regdate"),
                        timestamp(result, "lastlogin")
                );
            }
        },
        MCAUTH("SELECT player_id, player_name, password_hash, last_ip, last_session_start FROM mc_auth_accounts") {
            @Override
            public AuthRecord read(ResultSet result) throws SQLException {
                return record(
                        result.getString("player_id"),
                        result.getString("player_name"),
                        result.getString("password_hash"),
                        false,
                        result.getString("last_ip"),
                        result.getString("last_ip"),
                        result.getLong("last_session_start"),
                        result.getLong("last_session_start")
                );
            }
        },
        LIMBOAUTH("SELECT LOWERCASENICKNAME, NICKNAME, HASH, PREMIUMUUID, LOGINIP, IP, LOGINDATE, REGDATE FROM AUTH") {
            @Override
            public AuthRecord read(ResultSet result) throws SQLException {
                String premiumUuid = result.getString("PREMIUMUUID");
                return record(
                        result.getString("LOWERCASENICKNAME"),
                        result.getString("NICKNAME"),
                        result.getString("HASH"),
                        premiumUuid != null && !premiumUuid.isBlank(),
                        result.getString("IP"),
                        result.getString("LOGINIP"),
                        result.getLong("REGDATE"),
                        result.getLong("LOGINDATE")
                );
            }
        },
        NLOGIN("SELECT last_name, password, last_ip, last_seen, creation_date FROM nlogin") {
            @Override
            public AuthRecord read(ResultSet result) throws SQLException {
                return record(
                        result.getString("last_name"),
                        result.getString("last_name"),
                        result.getString("password"),
                        false,
                        result.getString("last_ip"),
                        result.getString("last_ip"),
                        timestamp(result, "creation_date"),
                        timestamp(result, "last_seen")
                );
            }
        },
        /** Свой UUID берётся из uniqueId; premiumId значит, что игрок входил по лицензии. */
        JPREMIUM("SELECT * FROM user_profiles") {
            @Override
            public AuthRecord read(ResultSet result) throws SQLException {
                String name = required(result.getString("lastNickname"), "нет ника");
                String premiumId = result.getString("premiumId");
                return imported(
                    uuid(result.getString("uniqueId")),
                    name,
                    MigratedPasswords.jpremium(result.getString("hashedPassword")),
                    premiumId != null && !premiumId.isBlank(),
                    optional(result, "firstAddress"),
                    optional(result, "lastAddress"),
                    timestamp(result, "firstSeen"),
                    timestamp(result, "lastSeen")
                );
            }
        },
        /**
         * Профиль без даты регистрации: берётся дата первого входа (если входов не было — момент переноса).
         * IP хранится как {@code INTEGER} (адрес в виде одного числа, big-endian байты адреса) — переводится
         * в точечную запись.
         */
        BARONESSAUTH(
            "SELECT p.\"ID\", p.\"UUID\", p.\"NAME\", p.\"PASSWORD\", p.\"PREMIUM\", "
                + "(SELECT MIN(l.\"date\") FROM \"BARONESSAUTH_LOGINS\" l WHERE l.\"PROFILE_ID\" = p.\"ID\") AS FIRST_LOGIN, "
                + "(SELECT MAX(l.\"date\") FROM \"BARONESSAUTH_LOGINS\" l WHERE l.\"PROFILE_ID\" = p.\"ID\") AS LAST_LOGIN, "
                + "(SELECT l.\"ADDRESS\" FROM \"BARONESSAUTH_LOGINS\" l WHERE l.\"PROFILE_ID\" = p.\"ID\" "
                + "ORDER BY l.\"date\" DESC LIMIT 1) AS LAST_ADDRESS "
                + "FROM \"BARONESSAUTH_PROFILES\" p") {
            @Override
            public AuthRecord read(ResultSet result) throws SQLException {
                String name = required(result.getString("NAME"), "нет ника");
                UUID id = UUID.fromString(required(result.getString("UUID"), "нет UUID"));
                PasswordHash password = BaronessAuthPasswords.read(result.getBytes("PASSWORD"));
                Object address = result.getObject("LAST_ADDRESS");
                String ip = address == null ? null : ipv4(((Number) address).intValue());
                long registeredAt = timestamp(result, "FIRST_LOGIN");
                long lastLoginAt = timestamp(result, "LAST_LOGIN");
                return imported(id, name, password, result.getBoolean("PREMIUM"), ip, ip, registeredAt, lastLoginAt);
            }
        },
        /** Лицензия не переносится: по этой базе нельзя надёжно понять, что игрок входит по ней. */
        LIBRELOGIN("SELECT * FROM librepremium_data") {
            @Override
            public AuthRecord read(ResultSet result) throws SQLException {
                String name = required(result.getString("last_nickname"), "нет ника");
                String ip = optional(result, "ip");
                return imported(
                    uuid(result.getString("uuid")),
                    name,
                    MigratedPasswords.libreLogin(result.getString("algo"), result.getString("hashed_password"),
                        result.getString("salt")),
                    false,
                    ip,
                    ip,
                    timestamp(result, "joined"),
                    timestamp(result, result.getTimestamp("last_authentication") != null ? "last_authentication" : "last_seen")
                );
            }
        };

        private static String required(String value, String problem) {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException(problem);
            }
            return value;
        }

        /** UUID с дефисами или без. */
        private static UUID uuid(String value) {
            String text = required(value, "нет UUID").replace("-", "");
            if (!text.matches("[0-9a-fA-F]{32}")) {
                throw new IllegalArgumentException("не UUID: " + value);
            }
            return UUID.fromString(text.replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5"));
        }

        /** Столбец, которого в старых версиях может не быть. */
        private static String optional(ResultSet result, String column) {
            try {
                return result.getString(column);
            } catch (SQLException absent) {
                return null;
            }
        }

        /** Адрес, собранный в одно число побайтово (big-endian), в точечную запись. */
        private static String ipv4(int address) {
            return ((address >>> 24) & 0xFF) + "." + ((address >>> 16) & 0xFF) + "." + ((address >>> 8) & 0xFF) + "." + (address & 0xFF);
        }

        private static AuthRecord imported(UUID id, String name, PasswordHash password, boolean premium,
                String registeredIp, String lastIp, long registeredAt, long lastLoginAt) {
            return new AuthRecord(id, name.toLowerCase(Locale.ROOT), name, password, registeredAt, lastLoginAt,
                premium, registeredIp, lastIp, null);
        }

        private final String query;

        Source(String query) {
            this.query = query;
        }

        public String query() {
            return query;
        }

        public String getQuery() {
            return query;
        }

        public abstract AuthRecord read(ResultSet result) throws SQLException;

        protected static AuthRecord record(
                String username,
                String realName,
                String password,
                boolean premium,
                String registeredIp,
                String lastIp,
                long registeredAt,
                long lastLoginAt
        ) {
            String normalized = username.toLowerCase(Locale.ROOT);
            HashAlgorithm algorithm;
            if (password != null && password.startsWith("$2")) {
                algorithm = HashAlgorithm.BCRYPT;
            } else if (password != null && password.startsWith("$argon2")) {
                algorithm = HashAlgorithm.ARGON2;
            } else if (password != null && password.startsWith("$SHA$")) {
                algorithm = HashAlgorithm.SHA256_AUTHME;
            } else {
                algorithm = HashAlgorithm.SHA256;
            }
            return new AuthRecord(
                    UUID.nameUUIDFromBytes(("OfflinePlayer:" + realName).getBytes(StandardCharsets.UTF_8)),
                    normalized,
                    realName,
                    PasswordHash.imported(algorithm, password),
                    registeredAt,
                    lastLoginAt,
                    premium,
                    registeredIp,
                    lastIp,
                    null
            );
        }

        protected static long timestamp(ResultSet result, String column) throws SQLException {
            Timestamp timestamp = result.getTimestamp(column);
            return timestamp != null ? timestamp.getTime() : System.currentTimeMillis();
        }
    }
}
