package ru.privatenull.pnauth.scout;

import ru.privatenull.pnauth.libs.Libraries;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** Любая база с драйвером JDBC. */
record SqlSource(String url, String user, String password) implements ScoutSource {
    @Override
    public List<Table> tables(int sample) throws SQLException {
        List<Table> tables = new ArrayList<>();
        try (Connection connection = open()) {
            for (Map.Entry<String, String> name : names(connection).entrySet()) {
                try (Statement statement = connection.createStatement()) {
                    statement.setMaxRows(sample);
                    try (ResultSet result = statement.executeQuery("SELECT * FROM " + name.getValue())) {
                        List<String> columns = columns(result);
                        List<Map<String, String>> rows = new ArrayList<>();
                        while (result.next() && rows.size() < sample) {
                            rows.add(row(result, columns));
                        }
                        tables.add(new Table(name.getKey(), columns, rows));
                    }
                } catch (SQLException unreadable) {
                    // Нет прав на одну таблицу — смотрим остальные.
                }
            }
        }
        return tables;
    }

    @Override
    public void each(String table, Consumer<Map<String, String>> row) throws SQLException {
        try (Connection connection = open(); Statement statement = connection.createStatement()) {
            String queryName = names(connection).get(table);
            if (queryName == null) {
                throw new SQLException("Таблица не найдена: " + table);
            }
            try (ResultSet result = statement.executeQuery("SELECT * FROM " + queryName)) {
                List<String> columns = columns(result);
                while (result.next()) {
                    row.accept(row(result, columns));
                }
            }
        }
    }

    /** Имя таблицы → как писать её в запросе. */
    private static Map<String, String> names(Connection connection) throws SQLException {
        DatabaseMetaData meta = connection.getMetaData();
        String quote = meta.getIdentifierQuoteString().trim();
        Map<String, String> names = new LinkedHashMap<>();
        try (ResultSet found = meta.getTables(connection.getCatalog(), null, "%", new String[] {"TABLE", "BASE TABLE", "VIEW"})) {
            while (found.next()) {
                String schema = found.getString("TABLE_SCHEM");
                if (schema != null && schema.toLowerCase(Locale.ROOT).matches("information_schema|pg_catalog|sys")) {
                    continue;
                }
                String name = found.getString("TABLE_NAME");
                names.put(name, (schema == null ? "" : quoted(schema, quote) + ".") + quoted(name, quote));
            }
        }
        return names;
    }

    private static List<String> columns(ResultSet result) throws SQLException {
        List<String> columns = new ArrayList<>();
        for (int i = 1; i <= result.getMetaData().getColumnCount(); i++) {
            columns.add(result.getMetaData().getColumnLabel(i));
        }
        return columns;
    }

    private static Map<String, String> row(ResultSet result, List<String> columns) throws SQLException {
        Map<String, String> row = new LinkedHashMap<>();
        for (String column : columns) {
            row.put(column, result.getString(column));
        }
        return row;
    }

    private static String quoted(String identifier, String quote) {
        return quote + identifier.replace(quote.isEmpty() ? "\"" : quote, "") + quote;
    }

    private Connection open() throws SQLException {
        Libraries.ensureJdbc(url);
        return user == null || user.isBlank() ? DriverManager.getConnection(url)
            : DriverManager.getConnection(url, user, password == null ? "" : password);
    }
}
