package ru.privatenull.pnauth.config.files;

import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ConfigSecret;

import java.time.Duration;

/** Файл {@code database.yml}: где хранятся аккаунты и как делаются копии. */
@ConfigComment({
    "pnAuth: база аккаунтов.",
    "Один сервер — SQLITE, ничего настраивать не нужно. Сеть серверов — MYSQL, MARIADB или POSTGRESQL.",
})
public class DatabaseFile {
    @ConfigComment("SQLITE, H2, MYSQL, MARIADB, POSTGRESQL или JDBC.")
    public String type = "SQLITE";

    @ConfigComment("Файл базы для SQLITE и H2, внутри папки pnAuth.")
    public String file = "auth.db";

    @ConfigComment("Подключение для MYSQL, MARIADB и POSTGRESQL.")
    public Connection connection = new Connection();

    @ConfigComment("Только для type: JDBC — полный адрес. Логин и пароль берутся из connection.")
    public String url = "";

    @ConfigComment({
        "Резервные копии: /pnauth backup. В копии хеши паролей, 2FA и привязки — не выкладывайте её.",
        "Копию с SQLite можно вернуть в MySQL и наоборот.",
    })
    public Backup backup = new Backup();

    public static class Connection {
        @ConfigComment("Адрес сервера базы.")
        public String host = "127.0.0.1";

        @ConfigComment("Порт. 0 — стандартный: 3306 для MySQL и MariaDB, 5432 для PostgreSQL.")
        public int port = 0;

        @ConfigComment("Имя базы.")
        public String database = "minecraft_auth";

        public String username = "";

        @ConfigSecret
        public String password = "";

        @ConfigComment("Шифрование до базы. Выключайте только для базы на этой же машине.")
        public boolean ssl = true;

        @ConfigComment("Часовой пояс сервера базы.")
        public String timezone = "UTC";
    }

    public static class Backup {
        @ConfigComment("Делать копии самому по расписанию.")
        public boolean enabled = true;

        @ConfigComment("Как часто.")
        public Duration every = Duration.ofHours(24);

        @ConfigComment("Сколько последних копий хранить.")
        public int keep = 7;

        @ConfigComment("Папка копий внутри папки pnAuth.")
        public String folder = "backups";
    }
}
