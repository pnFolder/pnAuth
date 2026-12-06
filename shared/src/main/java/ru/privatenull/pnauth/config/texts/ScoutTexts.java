package ru.privatenull.pnauth.config.texts;

import java.util.List;
import ru.privatenull.pnauth.message.Message;

/** Тексты Следопыта (/auth scout). */
public final class ScoutTexts {
    /** Английский вместо русского, объявленного в полях. */
    void english() {
        HELP = Message.of(List.of(
            "<color:#FFB347><bold>Scout</bold></color> <color:#69747E>import from an unknown "
                + "database</color>",
            "  <click:suggest_command:'/auth scout '><color:#FFC27A>[auth scout <path or "
                + "address>]</color></click> <color:#C2CBD3>find the table and columns (console)</color>",
            "  <color:#69747E>SQLite, H2, JSON, CSV, YAML, a plugin folder, mongodb://, mysql://user:password@host/db, "
                + "postgresql://…, jdbc:…</color>",
            "  <click:suggest_command:'/auth scout show'><color:#FFC27A>[show]</color></click> "
                + "<color:#C2CBD3>what was found</color>",
            "  <click:suggest_command:'/auth scout table '><color:#FFC27A>[table <name>]</color></click> "
                + "<color:#C2CBD3>choose another table</color>",
            "  <click:suggest_command:'/auth scout set '><color:#FFC27A>[set <field> "
                + "<column|->]</color></click> <color:#C2CBD3>point at a column yourself</color>",
            "  <click:suggest_command:'/auth scout why '><color:#FFC27A>[why <field>]</color></click> "
                + "<color:#C2CBD3>where the percentage comes from</color>",
            "  <click:suggest_command:'/auth scout test '><color:#FFC27A>[test <nick> "
                + "<password>]</color></click> <color:#C2CBD3>check a test player password (console)</color>",
            "  <click:suggest_command:'/auth scout ok'><color:#FFC27A>[ok]</color></click> "
                + "<color:#C2CBD3>confirm doubtful fields</color>",
            "  <click:suggest_command:'/auth scout import --check'><color:#FFC27A>[import "
                + "--check]</color></click> <color:#C2CBD3>dry run, nothing written</color>",
            "  <click:suggest_command:'/auth scout import'><color:#FFC27A>[import]</color></click> "
                + "<color:#C2CBD3>import; a backup is made first</color>"));
        CONSOLE_ONLY = Message.of("Console only: this command contains a password.");
        NOTHING_YET = Message.of("Connect a database from the console first: auth scout <path or address>.");
        TABLE = Message.of("Account table: {table}. Columns: {columns}");
        FIELD = Message.of("  {role} ← {column}  {percent}%  <click:suggest_command:'/auth scout set {role} "
            + "'><color:#FFC27A>[change]</color></click> <click:run_command:'/auth scout why "
            + "{role}'><color:#FFC27A>[why]</color></click>");
        DOUBT = Message.of("  <color:#FFB347>{role} ← {column}  {percent}%</color>  <click:run_command:'/auth scout "
            + "ok'><color:#FFC27A>[confirm all]</color></click> <click:suggest_command:'/auth scout set "
            + "{role} '><color:#FFC27A>[change]</color></click>");
        MISSING = Message.of("  <color:#69747E>{role} ← not found</color>  <click:suggest_command:'/auth scout set {role} "
            + "'><color:#FFC27A>[set]</color></click>");
        PICK = Message.of("  <click:run_command:'/auth scout table {table}'><color:#FFC27A>[table {table}]</color></click>");
        ACTIONS = Message.of("<click:run_command:'/auth scout ok'><color:#FFC27A>[Confirm]</color></click> "
            + "<click:suggest_command:'/auth scout test '><color:#FFC27A>[Test a password]</color></click> "
            + "<click:run_command:'/auth scout import --check'><color:#FFC27A>[Dry run]</color></click> "
            + "<click:suggest_command:'/auth scout import'><color:#FFC27A>[Import]</color></click>");
        WHY = Message.of("{role}: {why}");
        TEST_OK = Message.of("The password matches, method: {recipe}. Next: auth scout import --check");
        TEST_FAILED = Message.of("No known method matches this password. Check the password and salt fields.");
        NOT_READY = Message.of("Import is locked: a name field, a successful test and confirmed fields are required.");
        NO_FILE = Message.of("No such file or folder: {reason}");
        NO_DATABASE_IN_FOLDER = Message.of("No database and no JSON, CSV or YAML files in the folder. If the plugin uses a database server, give its address.");
        SEVERAL_DATABASES = Message.of("Several databases, name one file: {reason}");
        NOT_RECOGNIZED = Message.of("Unknown format. SQL, MongoDB, JSON, CSV and YAML work; export anything else to JSON or CSV.");
        WRONG_PASSWORD = Message.of("The database rejected the user or password.");
        UNREACHABLE = Message.of("Cannot reach the database server: check host, port and access from this machine.");
        UNKNOWN_DATABASE = Message.of("The server answers, but there is no such database.");
        NO_DRIVER = Message.of("There is no driver for this address.");
        ERROR = Message.of("Scout: {reason}");
    }

    public Message HELP = Message.of(List.of(
        "<color:#FFB347><bold>Следопыт</bold></color> <color:#69747E>перенос из незнакомой базы</color>",
        "  <click:suggest_command:'/auth scout '><color:#FFC27A>[auth scout <путь или "
            + "адрес>]</color></click> <color:#C2CBD3>найти таблицу и столбцы (консоль)</color>",
        "  <color:#69747E>SQLite, H2, JSON, CSV, YAML, папка плагина, mongodb://, mysql://логин:пароль@хост/база, "
            + "postgresql://…, jdbc:…</color>",
        "  <click:suggest_command:'/auth scout show'><color:#FFC27A>[show]</color></click> "
            + "<color:#C2CBD3>что найдено</color>",
        "  <click:suggest_command:'/auth scout table '><color:#FFC27A>[table <имя>]</color></click> "
            + "<color:#C2CBD3>выбрать другую таблицу</color>",
        "  <click:suggest_command:'/auth scout set '><color:#FFC27A>[set <поле> "
            + "<столбец|->]</color></click> <color:#C2CBD3>указать столбец самому</color>",
        "  <click:suggest_command:'/auth scout why '><color:#FFC27A>[why <поле>]</color></click> "
            + "<color:#C2CBD3>откуда такой процент</color>",
        "  <click:suggest_command:'/auth scout test '><color:#FFC27A>[test <ник> "
            + "<пароль>]</color></click> <color:#C2CBD3>проверить пароль тестового игрока (консоль)</color>",
        "  <click:suggest_command:'/auth scout ok'><color:#FFC27A>[ok]</color></click> "
            + "<color:#C2CBD3>подтвердить сомнительные поля</color>",
        "  <click:suggest_command:'/auth scout import --check'><color:#FFC27A>[import "
            + "--check]</color></click> <color:#C2CBD3>пробный прогон без записи</color>",
        "  <click:suggest_command:'/auth scout import'><color:#FFC27A>[import]</color></click> "
            + "<color:#C2CBD3>перенести; сначала делается копия базы</color>"));
    public Message CONSOLE_ONLY = Message.of("Эту команду — только из консоли: в ней пароль.");
    public Message NOTHING_YET = Message.of("Сначала подключите базу из консоли: auth scout <путь или адрес>.");
    public Message TABLE = Message.of("Таблица аккаунтов: {table}. Столбцы: {columns}");
    public Message FIELD = Message.of("  {role} ← {column}  {percent}%  <click:suggest_command:'/auth scout set {role} "
        + "'><color:#FFC27A>[изменить]</color></click> <click:run_command:'/auth scout why "
        + "{role}'><color:#FFC27A>[почему]</color></click>");
    public Message DOUBT = Message.of("  <color:#FFB347>{role} ← {column}  {percent}%</color>  <click:run_command:'/auth scout "
        + "ok'><color:#FFC27A>[подтвердить всё]</color></click> <click:suggest_command:'/auth scout set "
        + "{role} '><color:#FFC27A>[изменить]</color></click>");
    public Message MISSING = Message.of("  <color:#69747E>{role} ← не найдено</color>  <click:suggest_command:'/auth scout set {role} "
        + "'><color:#FFC27A>[указать]</color></click>");
    public Message PICK = Message.of("  <click:run_command:'/auth scout table {table}'><color:#FFC27A>[таблица "
        + "{table}]</color></click>");
    public Message ACTIONS = Message.of("<click:run_command:'/auth scout ok'><color:#FFC27A>[Подтвердить]</color></click> "
        + "<click:suggest_command:'/auth scout test '><color:#FFC27A>[Проверить паролем]</color></click> "
        + "<click:run_command:'/auth scout import --check'><color:#FFC27A>[Пробный "
        + "прогон]</color></click> <click:suggest_command:'/auth scout "
        + "import'><color:#FFC27A>[Перенести]</color></click>");
    public Message WHY = Message.of("{role}: {why}");
    public Message TEST_OK = Message.of("Пароль подошёл, способ: {recipe}. Дальше: auth scout import --check");
    public Message TEST_FAILED = Message.of("Пароль не подошёл ни одним известным способом. Проверьте поля password и salt.");
    public Message NOT_READY = Message.of("Перенос закрыт: нужны поле name, удачный test и подтверждённые поля.");
    public Message NO_FILE = Message.of("Нет такого файла или папки: {reason}");
    public Message NO_DATABASE_IN_FOLDER = Message.of("В папке нет ни базы, ни файлов JSON, CSV, YAML. Если плагин хранит игроков на сервере баз, дайте его "
        + "адрес.");
    public Message SEVERAL_DATABASES = Message.of("Баз несколько, укажите один файл: {reason}");
    public Message NOT_RECOGNIZED = Message.of("Не узнаю формат. Подходят SQL, MongoDB, JSON, CSV и YAML; другое выгрузите в JSON или CSV.");
    public Message WRONG_PASSWORD = Message.of("База не приняла логин или пароль.");
    public Message UNREACHABLE = Message.of("До сервера базы не достучаться: проверьте хост, порт и доступ с этой машины.");
    public Message UNKNOWN_DATABASE = Message.of("Сервер отвечает, но базы с таким именем нет.");
    public Message NO_DRIVER = Message.of("Для такого адреса нет драйвера.");
    public Message ERROR = Message.of("Следопыт: {reason}");
}
