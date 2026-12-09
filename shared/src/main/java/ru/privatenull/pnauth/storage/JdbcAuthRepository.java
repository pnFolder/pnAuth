package ru.privatenull.pnauth.storage;

import ru.privatenull.pnauth.libs.Libraries;
import ru.privatenull.pnauth.security.password.HashAlgorithm;
import ru.privatenull.pnauth.api.DialogPreference;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class JdbcAuthRepository implements AuthRepository {

    private final String url;
    private final String username;
    private final String password;

    public JdbcAuthRepository(String url) {
        this(url, null, null);
    }

    public JdbcAuthRepository(String url, String username) {
        this(url, username, null);
    }

    public JdbcAuthRepository(String url, String username, String password) {
        this.url = url;
        this.username = username != null ? username : "";
        this.password = password != null ? password : "";
        loadDriver(url);
        initialize();
    }

    @Override
    public Optional<AuthRecord> findByUniqueId(UUID uniqueId) {
        return find(
                "SELECT uuid, username, real_name, algorithm, salt, password_hash, iterations, registered_at, "
                        + "last_login_at, premium, registered_ip, last_ip, totp_secret, dialog_preference "
                        + "FROM pnauth_users WHERE uuid = ?",
                uniqueId.toString()
        );
    }

    @Override
    public Optional<AuthRecord> findByUsername(String username) {
        return find(
                "SELECT uuid, username, real_name, algorithm, salt, password_hash, iterations, registered_at, "
                        + "last_login_at, premium, registered_ip, last_ip, totp_secret, dialog_preference "
                        + "FROM pnauth_users WHERE username = ?",
                username.toLowerCase(Locale.ROOT)
        );
    }

    @Override
    public boolean create(AuthRecord record) {
        String sql = "INSERT INTO pnauth_users "
                + "(uuid, username, real_name, algorithm, salt, password_hash, iterations, registered_at, "
                + "last_login_at, premium, registered_ip, last_ip, totp_secret, dialog_preference) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, record.uniqueId().toString());
            statement.setString(2, record.username());
            statement.setString(3, record.realName());
            statement.setString(4, record.passwordHash().algorithm().name());
            statement.setString(5, record.passwordHash().salt());
            statement.setString(6, record.passwordHash().hash());
            statement.setInt(7, record.passwordHash().iterations());
            statement.setLong(8, record.registeredAt());
            if (record.lastLoginAt() == null) {
                statement.setNull(9, Types.BIGINT);
            } else {
                statement.setLong(9, record.lastLoginAt());
            }
            statement.setBoolean(10, record.premium());
            statement.setString(11, record.registeredIp());
            statement.setString(12, record.lastIp());
            statement.setString(13, record.totpSecret());
            statement.setString(14, record.dialogPreference().name());
            statement.executeUpdate();
            return true;
        } catch (SQLException exception) {
            if (isConstraintViolation(exception)) {
                return false;
            }
            throw new IllegalStateException("Could not create auth account", exception);
        }
    }

    @Override
    public boolean updateUsername(UUID uniqueId, String username) {
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement("UPDATE pnauth_users SET username = ? WHERE uuid = ?")) {
            statement.setString(1, username.toLowerCase(Locale.ROOT));
            statement.setString(2, uniqueId.toString());
            statement.executeUpdate();
            return true;
        } catch (SQLException exception) {
            if (isConstraintViolation(exception)) {
                return false;
            }
            throw new IllegalStateException("Could not update auth username", exception);
        }
    }

    @Override
    public boolean reassignUniqueId(UUID previousUniqueId, UUID currentUniqueId) {
        if (previousUniqueId.equals(currentUniqueId)) {
            return true;
        }
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement account = connection.prepareStatement("UPDATE pnauth_users SET uuid = ? WHERE uuid = ?");
                 PreparedStatement recovery = connection.prepareStatement("UPDATE pnauth_recovery_codes SET uuid = ? WHERE uuid = ?")) {
                account.setString(1, currentUniqueId.toString());
                account.setString(2, previousUniqueId.toString());
                if (account.executeUpdate() != 1) {
                    connection.rollback();
                    return false;
                }
                recovery.setString(1, currentUniqueId.toString());
                recovery.setString(2, previousUniqueId.toString());
                recovery.executeUpdate();
                connection.commit();
                return true;
            } catch (SQLException exception) {
                connection.rollback();
                if (isConstraintViolation(exception)) {
                    return false;
                }
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not reassign auth account UUID", exception);
        }
    }

    @Override
    public void updateLastLogin(UUID uniqueId, long timestamp) {
        executeUpdate("UPDATE pnauth_users SET last_login_at = ? WHERE uuid = ?", statement -> {
            statement.setLong(1, timestamp);
            statement.setString(2, uniqueId.toString());
        });
    }

    @Override
    public void updatePassword(UUID uniqueId, PasswordHash passwordHash) {
        executeUpdate("UPDATE pnauth_users SET algorithm = ?, salt = ?, password_hash = ?, iterations = ? WHERE uuid = ?", statement -> {
            statement.setString(1, passwordHash.algorithm().name());
            statement.setString(2, passwordHash.salt());
            statement.setString(3, passwordHash.hash());
            statement.setInt(4, passwordHash.iterations());
            statement.setString(5, uniqueId.toString());
        });
    }

    @Override
    public void updateLastIp(UUID uniqueId, String ip) {
        executeUpdate("UPDATE pnauth_users SET last_ip = ? WHERE uuid = ?", statement -> {
            statement.setString(1, ip);
            statement.setString(2, uniqueId.toString());
        });
    }

    @Override
    public void updatePremium(UUID uniqueId, boolean premium) {
        executeUpdate("UPDATE pnauth_users SET premium = ? WHERE uuid = ?", statement -> {
            statement.setBoolean(1, premium);
            statement.setString(2, uniqueId.toString());
        });
    }

    @Override
    public void updateTotpSecret(UUID uniqueId, String encryptedSecret) {
        executeUpdate("UPDATE pnauth_users SET totp_secret = ? WHERE uuid = ?", statement -> {
            statement.setString(1, encryptedSecret);
            statement.setString(2, uniqueId.toString());
        });
    }

    @Override
    public void updateDialogPreference(UUID uniqueId, DialogPreference preference) {
        executeUpdate("UPDATE pnauth_users SET dialog_preference = ? WHERE uuid = ?", statement -> {
            statement.setString(1, preference.name());
            statement.setString(2, uniqueId.toString());
        });
    }

    @Override
    public long countRegisteredIp(String ip) {
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM pnauth_users WHERE registered_ip = ?")) {
            statement.setString(1, ip);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getLong(1) : 0;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not count auth accounts", exception);
        }
    }

    @Override
    public List<AuthRecord> findByIp(String ip) {
        List<AuthRecord> records = new ArrayList<>();
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT uuid, username, real_name, algorithm, salt, password_hash, iterations, registered_at, "
                             + "last_login_at, premium, registered_ip, last_ip, totp_secret, dialog_preference "
                             + "FROM pnauth_users WHERE registered_ip = ? OR last_ip = ? ORDER BY username"
             )) {
            statement.setString(1, ip);
            statement.setString(2, ip);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    records.add(read(result));
                }
            }
            return records;
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not find auth accounts by IP", exception);
        }
    }

    @Override
    public Map<UUID, List<String>> findAllRecoveryCodes() {
        Map<UUID, List<String>> codes = new LinkedHashMap<>();
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement("SELECT uuid, code_hash FROM pnauth_recovery_codes");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                codes.computeIfAbsent(UUID.fromString(result.getString(1)), ignored -> new ArrayList<>())
                        .add(result.getString(2));
            }
            return codes;
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not read recovery codes", exception);
        }
    }

    @Override
    public List<AddonRow> findAllAddonData() {
        List<AddonRow> rows = new ArrayList<>();
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT namespace, owner_key, data_key, value_text, expires_at, updated_at FROM pnauth_addon_data");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                long expires = result.getLong(5);
                Long expiresAt = result.wasNull() ? null : expires;
                rows.add(new AddonRow(result.getString(1), result.getString(2), result.getString(3),
                        result.getString(4), expiresAt, result.getLong(6)));
            }
            return rows;
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not read addon data", exception);
        }
    }

    @Override
    public List<AuthRecord> findAll() {
        List<AuthRecord> records = new ArrayList<>();
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT uuid, username, real_name, algorithm, salt, password_hash, iterations, registered_at, "
                             + "last_login_at, premium, registered_ip, last_ip, totp_secret, dialog_preference FROM pnauth_users"
             );
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                records.add(read(result));
            }
            return records;
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not read auth accounts", exception);
        }
    }

    @Override
    public void deleteByUniqueId(UUID uniqueId) {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement account = connection.prepareStatement("DELETE FROM pnauth_users WHERE uuid = ?");
                 PreparedStatement recovery = connection.prepareStatement("DELETE FROM pnauth_recovery_codes WHERE uuid = ?")) {
                account.setString(1, uniqueId.toString());
                account.executeUpdate();
                recovery.setString(1, uniqueId.toString());
                recovery.executeUpdate();
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not delete auth account", exception);
        }
    }

    @Override
    public void clearRecoveryCodes(UUID uniqueId) {
        executeUpdate("DELETE FROM pnauth_recovery_codes WHERE uuid = ?", statement ->
                statement.setString(1, uniqueId.toString())
        );
    }

    @Override
    public void addRecoveryCode(UUID uniqueId, String codeHash) {
        executeUpdate("INSERT INTO pnauth_recovery_codes (uuid, code_hash) VALUES (?, ?)", statement -> {
            statement.setString(1, uniqueId.toString());
            statement.setString(2, codeHash);
        });
    }

    @Override
    public boolean consumeRecoveryCode(UUID uniqueId, String codeHash) {
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM pnauth_recovery_codes WHERE uuid = ? AND code_hash = ?")) {
            statement.setString(1, uniqueId.toString());
            statement.setString(2, codeHash);
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not consume recovery code", exception);
        }
    }

    @Override
    public void replaceTotpData(UUID uniqueId, String encryptedSecret, List<String> recoveryCodeHashes) {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement secret = connection.prepareStatement("UPDATE pnauth_users SET totp_secret = ? WHERE uuid = ?");
                 PreparedStatement clear = connection.prepareStatement("DELETE FROM pnauth_recovery_codes WHERE uuid = ?");
                 PreparedStatement add = connection.prepareStatement("INSERT INTO pnauth_recovery_codes (uuid, code_hash) VALUES (?, ?)")) {
                secret.setString(1, encryptedSecret);
                secret.setString(2, uniqueId.toString());
                secret.executeUpdate();
                clear.setString(1, uniqueId.toString());
                clear.executeUpdate();
                for (String codeHash : recoveryCodeHashes) {
                    add.setString(1, uniqueId.toString());
                    add.setString(2, codeHash);
                    add.addBatch();
                }
                add.executeBatch();
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not replace TOTP data", exception);
        }
    }

    @Override
    public void clearTotpData(UUID uniqueId) {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement secret = connection.prepareStatement("UPDATE pnauth_users SET totp_secret = NULL WHERE uuid = ?");
                 PreparedStatement clear = connection.prepareStatement("DELETE FROM pnauth_recovery_codes WHERE uuid = ?")) {
                secret.setString(1, uniqueId.toString());
                secret.executeUpdate();
            clear.setString(1, uniqueId.toString());
                clear.executeUpdate();
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not clear TOTP data", exception);
        }
    }

    @Override
    public Optional<String> findAddonData(String namespace, String owner, String key, long nowMillis) {
        String normalizedNamespace = AddonDataKeys.requireNamespace(namespace);
        String normalizedOwner = AddonDataKeys.requireOwner(owner);
        String normalizedKey = AddonDataKeys.requireKey(key);
        String sql = "SELECT value_text, expires_at FROM pnauth_addon_data "
                + "WHERE namespace = ? AND owner_key = ? AND data_key = ?";
        boolean expired = false;
        String value = null;
        try (Connection connection = open()) {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, normalizedNamespace);
                statement.setString(2, normalizedOwner);
                statement.setString(3, normalizedKey);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return Optional.empty();
                    }
                    long expiresAt = result.getLong("expires_at");
                    if (!result.wasNull() && expiresAt <= nowMillis) {
                        expired = true;
                    } else {
                        value = result.getString("value_text");
                    }
                }
            }
            if (expired) {
                deleteAddonRow(connection, normalizedNamespace, normalizedOwner, normalizedKey);
                return Optional.empty();
            }
            return Optional.of(value);
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not read addon data", exception);
        }
    }

    @Override
    public Map<String, String> findAddonEntries(String namespace, String owner, long nowMillis) {
        String normalizedNamespace = AddonDataKeys.requireNamespace(namespace);
        String normalizedOwner = AddonDataKeys.requireOwner(owner);
        String sql = "SELECT data_key, value_text, expires_at FROM pnauth_addon_data "
                + "WHERE namespace = ? AND owner_key = ? ORDER BY data_key";
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, normalizedNamespace);
            statement.setString(2, normalizedOwner);
            try (ResultSet result = statement.executeQuery()) {
                Map<String, String> entries = new LinkedHashMap<>();
                while (result.next()) {
                    long expiresAt = result.getLong("expires_at");
                    if (!result.wasNull() && expiresAt <= nowMillis) {
                        continue;
                    }
                    entries.put(result.getString("data_key"), result.getString("value_text"));
                }
                return Collections.unmodifiableMap(entries);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not list addon entries", exception);
        }
    }

    @Override
    public void putAddonData(
            String namespace,
            String owner,
            String key,
            String value,
            Long expiresAt,
            long updatedAt
    ) {
        String normalizedNamespace = AddonDataKeys.requireNamespace(namespace);
        String normalizedOwner = AddonDataKeys.requireOwner(owner);
        String normalizedKey = AddonDataKeys.requireKey(key);
        if (value == null) {
            throw new IllegalArgumentException("Addon value must not be null");
        }
        if (expiresAt != null && expiresAt <= updatedAt) {
            deleteAddonData(normalizedNamespace, normalizedOwner, normalizedKey);
            return;
        }
        String updateSql = "UPDATE pnauth_addon_data SET value_text = ?, expires_at = ?, updated_at = ? "
                + "WHERE namespace = ? AND owner_key = ? AND data_key = ?";
        String insertSql = "INSERT INTO pnauth_addon_data "
                + "(namespace, owner_key, data_key, value_text, expires_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection connection = open()) {
            if (updateAddonRow(connection, updateSql, value, expiresAt, updatedAt, normalizedNamespace, normalizedOwner, normalizedKey) > 0) {
                return;
            }
            try (PreparedStatement insert = connection.prepareStatement(insertSql)) {
                insert.setString(1, normalizedNamespace);
                insert.setString(2, normalizedOwner);
                insert.setString(3, normalizedKey);
                insert.setString(4, value);
                if (expiresAt == null) {
                    insert.setNull(5, Types.BIGINT);
                } else {
                    insert.setLong(5, expiresAt);
                }
                insert.setLong(6, updatedAt);
                insert.executeUpdate();
            } catch (SQLException insertFailure) {
                if (!isConstraintViolation(insertFailure)) {
                    throw insertFailure;
                }
                updateAddonRow(connection, updateSql, value, expiresAt, updatedAt, normalizedNamespace, normalizedOwner, normalizedKey);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not store addon data", exception);
        }
    }

    @Override
    public boolean deleteAddonData(String namespace, String owner, String key) {
        String normalizedNamespace = AddonDataKeys.requireNamespace(namespace);
        String normalizedOwner = AddonDataKeys.requireOwner(owner);
        String normalizedKey = AddonDataKeys.requireKey(key);
        try (Connection connection = open()) {
            return deleteAddonRow(connection, normalizedNamespace, normalizedOwner, normalizedKey);
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not delete addon data", exception);
        }
    }

    private boolean deleteAddonRow(Connection connection, String namespace, String owner, String key) throws SQLException {
        String sql = "DELETE FROM pnauth_addon_data WHERE namespace = ? AND owner_key = ? AND data_key = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, namespace);
            statement.setString(2, owner);
            statement.setString(3, key);
            return statement.executeUpdate() > 0;
        }
    }

    @Override
    public String claimAddonData(String namespace, String owner, String key, String value, long expiresAt, long nowMillis) {
        String normalizedNamespace = AddonDataKeys.requireNamespace(namespace);
        String normalizedOwner = AddonDataKeys.requireOwner(owner);
        String normalizedKey = AddonDataKeys.requireKey(key);
        // Каждый шаг — один оператор: база сама не даст двум узлам взять одну запись.
        String takeSql = "UPDATE pnauth_addon_data SET value_text = ?, expires_at = ?, updated_at = ? "
                + "WHERE namespace = ? AND owner_key = ? AND data_key = ? "
                + "AND (value_text = ? OR (expires_at IS NOT NULL AND expires_at <= ?))";
        String insertSql = "INSERT INTO pnauth_addon_data "
                + "(namespace, owner_key, data_key, value_text, expires_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)";
        String holderSql = "SELECT value_text FROM pnauth_addon_data WHERE namespace = ? AND owner_key = ? AND data_key = ? "
                + "AND (expires_at IS NULL OR expires_at > ?)";
        try (Connection connection = open()) {
            for (int attempt = 0; attempt < 5; attempt++) {
                try (PreparedStatement take = connection.prepareStatement(takeSql)) {
                    take.setString(1, value);
                    take.setLong(2, expiresAt);
                    take.setLong(3, nowMillis);
                    take.setString(4, normalizedNamespace);
                    take.setString(5, normalizedOwner);
                    take.setString(6, normalizedKey);
                    take.setString(7, value);
                    take.setLong(8, nowMillis);
                    if (take.executeUpdate() > 0) {
                        return value;
                    }
                }
                try (PreparedStatement insert = connection.prepareStatement(insertSql)) {
                    insert.setString(1, normalizedNamespace);
                    insert.setString(2, normalizedOwner);
                    insert.setString(3, normalizedKey);
                    insert.setString(4, value);
                    insert.setLong(5, expiresAt);
                    insert.setLong(6, nowMillis);
                    insert.executeUpdate();
                    return value;
                } catch (SQLException insertFailure) {
                    if (!isConstraintViolation(insertFailure)) {
                        throw insertFailure;
                    }
                }
                try (PreparedStatement holder = connection.prepareStatement(holderSql)) {
                    holder.setString(1, normalizedNamespace);
                    holder.setString(2, normalizedOwner);
                    holder.setString(3, normalizedKey);
                    holder.setLong(4, nowMillis);
                    try (ResultSet result = holder.executeQuery()) {
                        if (result.next()) {
                            return result.getString(1);
                        }
                    }
                }
                // Запись погасла или удалилась между шагами: пробуем снова.
            }
            throw new IllegalStateException("Could not claim addon data: the row keeps changing");
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not claim addon data", exception);
        }
    }

    @Override
    public boolean releaseAddonData(String namespace, String owner, String key, String value, long nowMillis) {
        String sql = "DELETE FROM pnauth_addon_data WHERE namespace = ? AND owner_key = ? AND data_key = ? AND value_text = ?";
        String normalizedNamespace = AddonDataKeys.requireNamespace(namespace);
        String normalizedOwner = AddonDataKeys.requireOwner(owner);
        String normalizedKey = AddonDataKeys.requireKey(key);
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, normalizedNamespace);
            statement.setString(2, normalizedOwner);
            statement.setString(3, normalizedKey);
            statement.setString(4, value);
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not release addon data", exception);
        }
    }

    @Override
    public void pruneExpiredAddonData(long nowMillis) {
        String sql = "DELETE FROM pnauth_addon_data WHERE expires_at IS NOT NULL AND expires_at <= ?";
        executeUpdate(sql, statement -> statement.setLong(1, nowMillis));
    }

    private int updateAddonRow(
            Connection connection,
            String sql,
            String value,
            Long expiresAt,
            long updatedAt,
            String namespace,
            String owner,
            String key
    ) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, value);
            if (expiresAt == null) {
                statement.setNull(2, Types.BIGINT);
            } else {
                statement.setLong(2, expiresAt);
            }
            statement.setLong(3, updatedAt);
            statement.setString(4, namespace);
            statement.setString(5, owner);
            statement.setString(6, key);
            return statement.executeUpdate();
        }
    }

    private Optional<AuthRecord> find(String sql, String value) {
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, value);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(read(result)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not read auth account", exception);
        }
    }

    private AuthRecord read(ResultSet result) throws SQLException {
        String lastLogin = result.getString("last_login_at");
        return new AuthRecord(
                UUID.fromString(result.getString("uuid")),
                result.getString("username"),
                result.getString("real_name"),
                new PasswordHash(
                        HashAlgorithm.fromStored(result.getString("algorithm")),
                        result.getString("salt"),
                        result.getString("password_hash"),
                        result.getInt("iterations")
                ),
                result.getLong("registered_at"),
                parseNullableLong(lastLogin),
                result.getBoolean("premium"),
                result.getString("registered_ip"),
                result.getString("last_ip"),
                result.getString("totp_secret"),
                preference(result.getString("dialog_preference"))
        );
    }

    private void executeUpdate(String sql, StatementBinder binder) {
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            binder.bind(statement);
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not update auth account", exception);
        }
    }

    private void initialize() {
        try (Connection connection = open();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS pnauth_users ("
                            + "uuid VARCHAR(36) PRIMARY KEY, "
                            + "username VARCHAR(16) NOT NULL UNIQUE, "
                            + "real_name VARCHAR(16) NOT NULL, "
                            + "algorithm VARCHAR(16) NOT NULL DEFAULT 'PBKDF2', "
                            + "salt VARCHAR(128) NOT NULL, "
                            + "password_hash VARCHAR(256) NOT NULL, "
                            + "iterations INTEGER NOT NULL, "
                            + "registered_at BIGINT NOT NULL, "
                            + "last_login_at BIGINT NULL, "
                            + "premium BOOLEAN NOT NULL DEFAULT FALSE, "
                            + "registered_ip VARCHAR(128) NULL, "
                            + "last_ip VARCHAR(128) NULL, "
                            + "totp_secret VARCHAR(512) NULL, "
                            + "dialog_preference VARCHAR(16) NOT NULL DEFAULT 'AUTO'"
                            + ")"
            );
            addColumn(statement, "real_name VARCHAR(16) NOT NULL DEFAULT ''");
            addColumn(statement, "algorithm VARCHAR(16) NOT NULL DEFAULT 'PBKDF2'");
            addColumn(statement, "premium BOOLEAN NOT NULL DEFAULT FALSE");
            addColumn(statement, "registered_ip VARCHAR(128) NULL");
            addColumn(statement, "last_ip VARCHAR(128) NULL");
            addColumn(statement, "totp_secret VARCHAR(512) NULL");
            addColumn(statement, "dialog_preference VARCHAR(16) NOT NULL DEFAULT 'AUTO'");
            statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS pnauth_recovery_codes ("
                            + "uuid VARCHAR(36) NOT NULL, "
                            + "code_hash VARCHAR(128) NOT NULL, "
                            + "PRIMARY KEY (uuid, code_hash)"
                            + ")"
            );
            statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS pnauth_addon_data ("
                            + "namespace VARCHAR(64) NOT NULL, "
                            + "owner_key VARCHAR(128) NOT NULL, "
                            + "data_key VARCHAR(128) NOT NULL, "
                            + "value_text TEXT NOT NULL, "
                            + "expires_at BIGINT NULL, "
                            + "updated_at BIGINT NOT NULL, "
                            + "PRIMARY KEY (namespace, owner_key, data_key)"
                            + ")"
            );
            try {
                statement.executeUpdate("CREATE INDEX pnauth_addon_expires_idx ON pnauth_addon_data (expires_at)");
            } catch (SQLException ignored) {
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not initialize auth database", exception);
        }
    }

    private Connection open() throws SQLException {
        Libraries.ensureJdbc(url);
        if (username.isBlank()) {
            return DriverManager.getConnection(url);
        }
        return DriverManager.getConnection(url, username, password);
    }

    @FunctionalInterface
    private interface StatementBinder {
        void bind(PreparedStatement statement) throws SQLException;
    }

    private static Long parseNullableLong(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static void addColumn(Statement statement, String definition) {
        try {
            statement.executeUpdate("ALTER TABLE pnauth_users ADD COLUMN " + definition);
        } catch (SQLException exception) {
            if (!isDuplicateColumn(exception)) {
                throw new IllegalStateException("Could not migrate auth database column: " + definition, exception);
            }
        }
    }

    private static boolean isDuplicateColumn(SQLException exception) {
        String state = exception.getSQLState();
        if ("42701".equals(state) || "42S21".equals(state) || exception.getErrorCode() == 1060 || exception.getErrorCode() == 42121) {
            return true;
        }
        String message = exception.getMessage();
        return message != null && message.toLowerCase(Locale.ROOT).contains("duplicate column");
    }

    private static DialogPreference preference(String value) {
        if (value == null) {
            return DialogPreference.AUTO;
        }
        try {
            return DialogPreference.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return DialogPreference.AUTO;
        }
    }

    private static void loadDriver(String url) {
        Libraries.ensureJdbc(url);
        String driver;
        if (url.startsWith("jdbc:sqlite:")) {
            driver = "org.sqlite.JDBC";
        } else if (url.startsWith("jdbc:mysql:")) {
            driver = "com.mysql.cj.jdbc.Driver";
        } else if (url.startsWith("jdbc:mariadb:")) {
            driver = "org.mariadb.jdbc.Driver";
        } else if (url.startsWith("jdbc:h2:")) {
            driver = "org.h2.Driver";
        } else if (url.startsWith("jdbc:postgresql:")) {
            driver = "org.postgresql.Driver";
        } else {
            driver = null;
        }
        if (driver == null) {
            return;
        }
        try {
            Class.forName(driver);
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException("JDBC driver is missing: " + driver, exception);
        }
    }

    private static boolean isConstraintViolation(SQLException exception) {
        String state = exception.getSQLState();
        return "23000".equals(state) || "23505".equals(state) || exception.getErrorCode() == 19;
    }
}
