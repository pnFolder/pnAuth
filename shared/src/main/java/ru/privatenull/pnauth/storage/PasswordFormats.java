package ru.privatenull.pnauth.storage;

import ru.privatenull.pnauth.security.password.HashAlgorithm;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Какие форматы паролей лежат в базе: по ним на старте решается, какие библиотеки качать.
 * Таблицу создаёт {@link JdbcAuthRepository}, поэтому читать можно только после него.
 *
 * @param stored алгоритмы, которые есть в базе
 * @param chains строки цепочек старых хешей (шаги и хеш)
 */
public record PasswordFormats(Set<HashAlgorithm> stored, List<String> chains) {
    public static PasswordFormats read(String url, String username, String password) {
        try (Connection connection = username == null || username.isBlank()
                ? DriverManager.getConnection(url)
                : DriverManager.getConnection(url, username, password)) {
            Set<HashAlgorithm> stored = EnumSet.noneOf(HashAlgorithm.class);
            for (String value : strings(connection, "SELECT DISTINCT algorithm FROM pnauth_users")) {
                stored.add(HashAlgorithm.fromStored(value));
            }
            return new PasswordFormats(stored,
                    strings(connection, "SELECT password_hash FROM pnauth_users WHERE algorithm = 'LEGACY_CHAIN'"));
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not read password formats", exception);
        }
    }

    private static List<String> strings(Connection connection, String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            List<String> values = new ArrayList<>();
            while (result.next()) {
                values.add(result.getString(1));
            }
            return values;
        }
    }
}
