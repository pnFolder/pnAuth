package ru.privatenull.pnauth.config.files;

import java.util.Locale;
import java.time.ZoneId;
import java.nio.file.Path;
import java.io.IOException;
import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ConfigSecret;

import java.time.Duration;

/** Файл {@code config.yml → database}: где хранятся аккаунты и как делаются копии. */
@ConfigComment({
    "pnAuth: база аккаунтов.",
    "Один сервер — SQLITE, ничего настраивать не нужно. Сеть серверов — MYSQL, MARIADB или POSTGRESQL.",
    "Связано: несколько прокси на одной базе — config.yml → network.cluster.",
    "Изменили файл — выполните /auth reload.",
    "Время: 30s, 5m, 2h, 7d; ещё ms, w (недели), mo (месяцы), y (годы). Можно складывать: 1h30m.",
})
public class DatabaseFile {
    @ConfigComment({
        "Где хранить аккаунты:",
        "SQLITE — файл в папке pnAuth, настраивать ничего не нужно.",
        "H2 — тоже файл в папке pnAuth.",
        "MYSQL — сервер MySQL, настройки в connection.",
        "MARIADB — сервер MariaDB, настройки в connection.",
        "POSTGRESQL — сервер PostgreSQL, настройки в connection.",
        "JDBC — своя база по полному адресу из url.",
    })
    public String TYPE = "SQLITE";

    @ConfigComment("Файл базы для SQLITE и H2, внутри папки pnAuth.")
    public String FILE = "auth.db";

    @ConfigComment("Подключение для MYSQL, MARIADB и POSTGRESQL.")
    public Connection CONNECTION = new Connection();

    @ConfigComment("Только для type: JDBC — полный адрес. Логин и пароль берутся из connection.")
    public String URL = "";

    @ConfigComment({
        "Резервные копии: /pnauth backup. В копии хеши паролей, 2FA и привязки — не выкладывайте её.",
        "Копию с SQLite можно вернуть в MySQL и наоборот.",
    })
    public Backup BACKUP = new Backup();

    /** Готовый JDBC-адрес из настроек. {@code folder} — папка pnAuth: от неё считается {@link #FILE}. */
    public Address address(Path folder) throws IOException {
        DatabaseFile database = this;
        String type = database.TYPE != null ? database.TYPE.trim().toUpperCase(Locale.ROOT) : "";
        if ("SQLITE".equals(type) || "H2".equals(type)) {
            if (database.FILE == null || database.FILE.isBlank()) {
                return new Address("jdbc:sqlite:" + folder.resolve("auth.db"), "", "");
            }
            Path file = Path.of(database.FILE);
            if (!file.isAbsolute() && folder != null) {
                file = folder.resolve(file);
            }
            return new Address(
                "jdbc:" + type.toLowerCase(Locale.ROOT) + ("H2".equals(type) ? ":file:" : ":")
                    + file.toAbsolutePath().normalize(),
                "",
                ""
            );
        }
        if ("MYSQL".equals(type) || "MARIADB".equals(type) || "POSTGRESQL".equals(type)) {
            DatabaseFile.Connection connection = database.CONNECTION != null ? database.CONNECTION : new Connection();
            int port = connection.PORT > 0 ? connection.PORT : ("POSTGRESQL".equals(type) ? 5432 : 3306);
            if (connection.HOST == null || connection.HOST.isBlank()
                || connection.DATABASE == null || connection.DATABASE.isBlank()
                || port > 65_535) {
                throw new IOException(
                    "Некорректные параметры подключения к базе данных " + type.toLowerCase(Locale.ROOT) + ". "
                        + "Проверьте host, port и database в config.yml → database.connection."
                );
            }
            String scheme;
            if ("MARIADB".equals(type)) {
                scheme = "mariadb";
            } else if ("POSTGRESQL".equals(type)) {
                scheme = "postgresql";
            } else {
                scheme = "mysql";
            }
            String timezone = (connection.TIMEZONE == null || connection.TIMEZONE.isBlank())
                ? "UTC"
                : connection.TIMEZONE;
            try {
                ZoneId.of(timezone);
            } catch (RuntimeException exception) {
                throw new IOException(
                    "Неизвестный часовой пояс базы config.yml → database.connection.timezone: '" + timezone + "'. "
                        + "Укажите корректный идентификатор зоны (например, UTC или Europe/Moscow).",
                    exception
                );
            }
            String query = switch (type) {
                case "MYSQL" -> "sslMode=" + (connection.SSL ? "VERIFY_IDENTITY" : "DISABLED")
                    + "&serverTimezone=" + timezone;
                case "MARIADB" -> "sslMode=" + (connection.SSL ? "VERIFY_FULL" : "DISABLE")
                    + "&serverTimezone=" + timezone;
                case "POSTGRESQL" -> "sslmode=" + (connection.SSL ? "verify-full" : "disable");
                default -> throw new IllegalStateException("Unexpected database type: " + type);
            };
            return new Address(
                "jdbc:" + scheme + "://" + connection.HOST + ":" + port + "/" + connection.DATABASE + "?" + query,
                connection.USERNAME != null ? connection.USERNAME : "",
                connection.PASSWORD != null ? connection.PASSWORD : ""
            );
        }
        if ("JDBC".equals(type)) {
            if (database.URL == null || database.URL.isBlank()) {
                throw new IOException("Параметр database.url не может быть пустым при database.type: JDBC. Укажите JDBC-строку подключения.");
            }
            DatabaseFile.Connection connection = database.CONNECTION != null ? database.CONNECTION : new Connection();
            return new Address(
                database.URL,
                connection.USERNAME != null ? connection.USERNAME : "",
                connection.PASSWORD != null ? connection.PASSWORD : ""
            );
        }
        throw new IOException(
            "Неизвестный тип базы данных database.type: '" + database.TYPE + "'. "
                + "Доступные варианты: SQLITE, H2, MYSQL, MARIADB, POSTGRESQL, JDBC."
        );
    }

    /** Куда подключаться: {@code Config.DATABASE.address(folder)}. */
    public record Address(String url, String username, String password) {
    }

    public static class Connection {
        @ConfigComment("Адрес сервера базы.")
        public String HOST = "127.0.0.1";

        @ConfigComment("Порт. 0 — стандартный: 3306 для MySQL и MariaDB, 5432 для PostgreSQL.")
        public int PORT = 0;

        @ConfigComment("Имя базы.")
        public String DATABASE = "minecraft_auth";

        @ConfigComment("Имя пользователя базы.")
        public String USERNAME = "";

        @ConfigComment("Пароль базы. Можно ${ENV:ИМЯ}.")
        @ConfigSecret
        public String PASSWORD = "";

        @ConfigComment("Шифрование до базы. Выключайте только для базы на этой же машине.")
        public boolean SSL = true;

        @ConfigComment("Часовой пояс сервера базы.")
        public String TIMEZONE = "UTC";
    }

    public static class Backup {
        @ConfigComment("Делать копии самому по расписанию.")
        public boolean ENABLED = true;

        @ConfigComment("Как часто.")
        public Duration EVERY = Duration.ofHours(24);

        @ConfigComment("Сколько последних копий хранить.")
        public int KEEP = 7;

        @ConfigComment("Папка копий внутри папки pnAuth.")
        public String FOLDER = "backups";

        /** Как часто делать копии на деле: не чаще раза в час. */
        public Duration interval() {
            return EVERY == null || EVERY.compareTo(Duration.ofHours(1)) < 0 ? Duration.ofHours(1) : EVERY;
        }

        /** Сколько копий хранить: хотя бы одну. */
        public int keep() {
            return Math.max(1, KEEP);
        }

        /** Папка копий. */
        public String folder() {
            return FOLDER == null || FOLDER.isBlank() ? "backups" : FOLDER;
        }
    }
}
