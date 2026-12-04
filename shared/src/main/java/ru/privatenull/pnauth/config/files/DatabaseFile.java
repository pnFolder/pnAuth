package ru.privatenull.pnauth.config.files;

import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ConfigSecret;

import java.time.Duration;

/** Файл {@code database.yml}: где хранятся аккаунты и как делаются копии. */
@ConfigComment({
    "pnAuth: база аккаунтов.",
    "Один сервер — SQLITE, ничего настраивать не нужно. Сеть серверов — MYSQL, MARIADB или POSTGRESQL.",
    "Связано: несколько прокси на одной базе — network.yml → cluster.",
    "Изменили файл — выполните /auth reload.",
    "Время: 30s, 5m, 2h, 7d; ещё ms, w (недели), mo (месяцы), y (годы). Можно складывать: 1h30m.",
})
public class DatabaseFile {
    @ConfigComment("SQLITE, H2, MYSQL, MARIADB, POSTGRESQL или JDBC.")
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
    }
}
