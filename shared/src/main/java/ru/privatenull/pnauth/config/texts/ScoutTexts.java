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
        CONSOLE_ONLY = Message.of(List.of(
            "  <color:#FFB347>⚠</color>  <color:#FFF4E3>Console only</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>this command contains a password.</color>"));
        NOTHING_YET = Message.of(List.of(
            "  <color:#FFB347>⚠</color>  <color:#FFF4E3>Connect a database from the console first</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>auth scout <path or address>.</color>"));
        TABLE = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>Account table: {table}. Columns: {columns}</color>");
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
        TEST_OK = Message.of(List.of(
            "  <color:#9EFC65>✔</color>  <color:#EFFFF2>The password matches, method</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>{recipe}. Next: auth scout import --check</color>"));
        TEST_FAILED = Message.of(List.of(
            "  <color:#FF8A8A>✖</color>  <color:#FFE3E3>No known method matches this password</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>Check the password and salt fields.</color>"));
        NOT_READY = Message.of(List.of(
            "  <color:#FFB347>⚠</color>  <color:#FFF4E3>Import is locked</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>a name field, a successful test and confirmed fields are required.</color>"));
        NO_FILE = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFE3E3>No such file or folder: {reason}</color>");
        NO_DATABASE_IN_FOLDER = Message.of(List.of(
            "  <color:#FF8A8A>✖</color>  <color:#FFE3E3>No database and no JSON, CSV or YAML files in the folder</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>If the plugin uses a database server, give its address.</color>"));
        SEVERAL_DATABASES = Message.of("  <color:#FFB347>⚠</color>  <color:#FFF4E3>Several databases, name one file: {reason}</color>");
        NOT_RECOGNIZED = Message.of(List.of(
            "  <color:#FF8A8A>✖</color>  <color:#FFE3E3>Unknown format</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>SQL, MongoDB, JSON, CSV and YAML work; export anything else to JSON or CSV.</color>"));
        WRONG_PASSWORD = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFE3E3>The database rejected the user or password</color>");
        UNREACHABLE = Message.of(List.of(
            "  <color:#FF8A8A>✖</color>  <color:#FFE3E3>Cannot reach the database server</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>check host, port and access from this machine.</color>"));
        UNKNOWN_DATABASE = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFE3E3>The server answers, but there is no such database</color>");
        NO_DRIVER = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFE3E3>There is no driver for this address</color>");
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
    public Message CONSOLE_ONLY = Message.of(List.of(
            "  <color:#FFB347>⚠</color>  <color:#FFF4E3>Эту команду — только из консоли</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>в ней пароль.</color>"));
    public Message NOTHING_YET = Message.of(List.of(
            "  <color:#FFB347>⚠</color>  <color:#FFF4E3>Сначала подключите базу из консоли</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>auth scout <путь или адрес>.</color>"));
    public Message TABLE = Message.of(List.of(
            "  <color:#FFB347>✦</color>  <color:#FFFFFF>Таблица аккаунтов</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>{table}. Столбцы: {columns}</color>"));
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
    public Message TEST_OK = Message.of(List.of(
            "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Пароль подошёл, способ</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>{recipe}. Дальше: auth scout import --check</color>"));
    public Message TEST_FAILED = Message.of(List.of(
            "  <color:#FF8A8A>✖</color>  <color:#FFE3E3>Пароль не подошёл ни одним известным способом</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>Проверьте поля password и salt.</color>"));
    public Message NOT_READY = Message.of(List.of(
            "  <color:#FFB347>⚠</color>  <color:#FFF4E3>Перенос закрыт</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>нужны поле name, удачный test и подтверждённые поля.</color>"));
    public Message NO_FILE = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFE3E3>Нет такого файла или папки: {reason}</color>");
    public Message NO_DATABASE_IN_FOLDER = Message.of(List.of(
            "  <color:#FF8A8A>✖</color>  <color:#FFE3E3>В папке нет ни базы, ни файлов JSON, CSV, YAML</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>Если плагин хранит игроков на сервере баз, дайте его адрес.</color>"));
    public Message SEVERAL_DATABASES = Message.of("  <color:#FFB347>⚠</color>  <color:#FFF4E3>Баз несколько, укажите один файл: {reason}</color>");
    public Message NOT_RECOGNIZED = Message.of(List.of(
            "  <color:#FF8A8A>✖</color>  <color:#FFE3E3>Не узнаю формат</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>Подходят SQL, MongoDB, JSON, CSV и YAML; другое выгрузите в JSON или CSV.</color>"));
    public Message WRONG_PASSWORD = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFE3E3>База не приняла логин или пароль</color>");
    public Message UNREACHABLE = Message.of(List.of(
            "  <color:#FF8A8A>✖</color>  <color:#FFE3E3>До сервера базы не достучаться</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>проверьте хост, порт и доступ с этой машины.</color>"));
    public Message UNKNOWN_DATABASE = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFE3E3>Сервер отвечает, но базы с таким именем нет</color>");
    public Message NO_DRIVER = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFE3E3>Для такого адреса нет драйвера</color>");
    public Message ERROR = Message.of("Следопыт: {reason}");
}
