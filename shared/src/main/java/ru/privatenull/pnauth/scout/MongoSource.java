package ru.privatenull.pnauth.scout;

import com.mongodb.ConnectionString;
import com.mongodb.MongoException;
import com.mongodb.MongoSecurityException;
import com.mongodb.MongoTimeoutException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.bson.Document;
import org.bson.UuidRepresentation;
import org.bson.types.Binary;

/** MongoDB: коллекция — это таблица. Имя базы берётся из адреса: {@code mongodb://хост/база}. */
record MongoSource(String url) implements ScoutSource {
    @Override
    public List<Table> tables(int sample) throws SQLException {
        return call(database -> {
            List<Table> tables = new ArrayList<>();
            for (String name : database.listCollectionNames()) {
                List<Map<String, String>> rows = new ArrayList<>();
                database.getCollection(name).find().limit(sample).forEach(document -> rows.add(row(document)));
                tables.add(Documents.table(name, rows, sample));
            }
            return tables;
        });
    }

    @Override
    public void each(String table, Consumer<Map<String, String>> row) throws SQLException {
        call(database -> {
            database.getCollection(table).find().forEach(document -> row.accept(row(document)));
            return null;
        });
    }

    static Map<String, String> row(Document document) {
        Document plain = new Document(document);
        plain.replaceAll((key, value) -> value instanceof UUID || value instanceof org.bson.types.ObjectId ? value.toString()
            : value instanceof Binary ? null : value);
        return Documents.flat(plain);
    }

    private interface Work<T> {
        T run(MongoDatabase database);
    }

    /** Ошибки MongoDB переводятся в коды SQLState, чтобы объяснялись теми же словами, что и SQL. */
    private <T> T call(Work<T> work) throws SQLException {
        try {
            ConnectionString address = new ConnectionString(url);
            if (address.getDatabase() == null) {
                throw new SQLException("unknown database", "3D000");
            }
            var settings = com.mongodb.MongoClientSettings.builder().applyConnectionString(address)
                .uuidRepresentation(UuidRepresentation.STANDARD)
                .applyToClusterSettings(cluster -> cluster.serverSelectionTimeout(8, java.util.concurrent.TimeUnit.SECONDS))
                .build();
            try (MongoClient client = MongoClients.create(settings)) {
                return work.run(client.getDatabase(address.getDatabase()));
            }
        } catch (MongoSecurityException denied) {
            throw new SQLException("authentication failed", "28000");
        } catch (MongoTimeoutException silent) {
            // Неверный пароль тоже кончается таймаутом выбора сервера.
            String why = String.valueOf(silent.getMessage()).contains("Authentication") ? "28000" : "08001";
            throw new SQLException("connection refused", why);
        } catch (MongoException | IllegalArgumentException failure) {
            // Без причины: в ней бывает адрес с паролем.
            throw new SQLException("MongoDB " + failure.getClass().getSimpleName(), "HY000");
        }
    }
}
