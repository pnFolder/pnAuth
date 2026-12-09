package ru.privatenull.pnauth.scout;

import ru.privatenull.pnauth.libs.Libraries;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Откуда Следопыт читает игроков: SQL, MongoDB или файлы. Всё приводится к таблицам из строк
 * «столбец → текст», поэтому оценки, проверка паролем и перенос одни на всех. Только чтение.
 */
interface ScoutSource {
    /** Имя таблицы и первые строки: по ним Следопыт угадывает поля. */
    record Table(String name, List<String> columns, List<Map<String, String>> rows) {
        List<String> values(String column) {
            return rows.stream().map(row -> row.get(column)).toList();
        }
    }

    List<Table> tables(int sample) throws SQLException;

    /** Все строки таблицы по одной. */
    void each(String table, Consumer<Map<String, String>> row) throws SQLException;

    static ScoutSource of(ScoutAddress address) {
        String url = address.url();
        if (url.startsWith("jdbc:")) {
            return new SqlSource(url, address.user(), address.password());
        }
        if (url.startsWith("mongodb")) {
            Libraries.ensure(Libraries.Lib.MONGODB);
        }
        return url.startsWith("mongodb") ? new MongoSource(url) : new FileSource(java.nio.file.Path.of(url.substring("file:".length())));
    }
}
