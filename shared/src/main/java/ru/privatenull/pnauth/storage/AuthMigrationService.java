package ru.privatenull.pnauth.storage;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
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

    public CompletableFuture<Integer> migrate(Source source, String jdbcUrl, String username, String password) {
        Supplier<Integer> work = () -> run(source, jdbcUrl, username, password);
        CompletableFuture<Integer> result = submitWork != null
                ? submitWork.apply(work)
                : CompletableFuture.supplyAsync(work, Objects.requireNonNull(executor));
        pending.add(result);
        result.whenComplete((ignored, error) -> pending.remove(result));
        return result;
    }

    private int run(Source source, String url, String username, String password) {
        int migrated = 0;
        try (Connection conn = (username == null || username.isBlank())
                ? DriverManager.getConnection(url)
                : DriverManager.getConnection(url, username, password != null ? password : "");
             Statement statement = conn.createStatement();
             ResultSet result = statement.executeQuery(source.query())) {
            while (result.next()) {
                AuthRecord record = source.read(result);
                if (target.create(record)) {
                    migrated++;
                }
            }
            return migrated;
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not migrate authentication database", exception);
        }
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
        };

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
            String algorithm;
            if (password != null && password.startsWith("$2")) {
                algorithm = "BCRYPT";
            } else if (password != null && password.startsWith("$argon2")) {
                algorithm = "ARGON2";
            } else if (password != null && password.startsWith("$SHA$")) {
                algorithm = "SHA256_AUTHME";
            } else {
                algorithm = "SHA256";
            }
            return new AuthRecord(
                    UUID.nameUUIDFromBytes(("OfflinePlayer:" + realName).getBytes(StandardCharsets.UTF_8)),
                    normalized,
                    realName,
                    PasswordHash.legacy(algorithm, password != null ? password : ""),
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
