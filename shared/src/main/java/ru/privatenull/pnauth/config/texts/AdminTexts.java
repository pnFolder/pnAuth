package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.message.Message;
import java.util.List;

/** Файл {@code texts/admin.yml}: админ-команды и уведомления. Русский — в полях, английский ставит english() в том же классе. */
public final class AdminTexts {
    /** Английский вместо русского, объявленного в полях. */
    public void english() {
        ADMIN.english();
        ADMIN_HELP = Message.of(List.of(
            "",
            "  <gradient:#FFB347:#FF772A><bold>Admin commands</bold></gradient>  <color:#69747E>click to "
                + "insert</color>",
            "/pnauth info <player> — account details",
            "/pnauth ip <IP | player> — accounts from one IP",
            "/pnauth unlink <player> — unlink a messenger of a player",
            "/pnauth figures — all login figures",
            "/pnauth alerts — multi-account alerts on/off",
            "/pnauth unlock <player | IP> — lift blocks",
            "/pnauth freeze <player> — close the login to an account",
            "/pnauth unfreeze <player> — open it again",
            "/pnauth limbo [restart] — embedded server",
            "/pnauth config — settings files",
            "/pnauth changepassword <player> <password> — new password",
            "/pnauth forcelogin <player> — log in without password",
            "/pnauth forceregister <player> <password> — register",
            "/pnauth forcepremium <player> — premium login",
            "/pnauth unregister <player> — delete account",
            "/pnauth backup [list | restore] — backups",
            "/pnauth migrate <plugin> <JDBC URL> — import from another plugin",
            "/pnauth broadcast <text> — announce to all",
            "/pnauth reload — reload settings"));
        BROADCAST.english();
        CONFIG.english();
    }

    public Admin ADMIN = new Admin();
    public Message ADMIN_HELP = Message.of(List.of(
        "",
        "  <gradient:#FFB347:#FF772A><bold>Команды администратора</bold></gradient>  "
            + "<color:#69747E>нажмите, чтобы вставить</color>",
        "/pnauth info <игрок> — всё об аккаунте",
        "/pnauth ip <IP | игрок> — аккаунты с одного IP",
        "/pnauth unlink <игрок> — отвязать мессенджер игрока",
        "/pnauth figures — все фигуры входа",
        "/pnauth alerts — уведомления о мультиаккаунтах",
        "/pnauth unlock <игрок | IP> — снять блокировки",
        "/pnauth freeze <игрок> — закрыть вход в аккаунт",
        "/pnauth unfreeze <игрок> — открыть снова",
        "/pnauth limbo [restart] — встроенный сервер",
        "/pnauth config — файлы настроек",
        "/pnauth changepassword <игрок> <пароль> — новый пароль",
        "/pnauth forcelogin <игрок> — пустить без пароля",
        "/pnauth forceregister <игрок> <пароль> — зарегистрировать",
        "/pnauth forcepremium <игрок> — вход по лицензии",
        "/pnauth unregister <игрок> — удалить аккаунт",
        "/pnauth backup [list | restore] — резервные копии",
        "/pnauth migrate <плагин> <JDBC URL> — перенос из другого плагина",
        "/pnauth broadcast <текст> — объявление всем",
        "/pnauth reload — перечитать настройки"));
    public Broadcast BROADCAST = new Broadcast();
    public Config CONFIG = new Config();

    public static final class Admin {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            USAGE = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                    + "<click:suggest_command:'/auth '><hover:show_text:' "
                    + "<color:#FFC27A><bold>/auth</bold></color><newline><newline> <color:#C2CBD3>Account "
                    + "management</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>/auth</underlined></color> "
                    + "<color:#69747E><info|ip|alerts|figures|unlink|unlock|freeze|unfreeze|backup|unregister|changepas"
                    + "sword|forcelogin|forceregister|forcepremium|broadcast|migrate></color></hover></click></color>");
            COMMANDS.english();
            UNLINK.english();
            UNREGISTER.english();
            CHANGEPASSWORD.english();
            FORCELOGIN.english();
            FORCEREGISTER.english();
            FORCEPREMIUM.english();
            MIGRATE.english();
            SCOUT.english();
            PRESENCE.english();
            BROADCAST.english();
            INFO.english();
            IP.english();
            ALTS.english();
            AUDIT.english();
            PREFS.english();
            LIMBO.english();
            FILES.english();
            UNLOCK.english();
            FREEZE.english();
            BACKUP.english();
        }

        public Message USAGE = Message.of(
            "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                + "<click:suggest_command:'/auth '><hover:show_text:' "
                + "<color:#FFC27A><bold>/auth</bold></color><newline><newline> <color:#C2CBD3>Управление "
                + "аккаунтами</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/auth</underlined></color> "
                + "<color:#69747E><info|ip|alerts|figures|unlink|unlock|freeze|unfreeze|backup|unregister|changepas"
                + "sword|forcelogin|forceregister|forcepremium|broadcast|migrate></color></hover></click></color>");
        public AdminSectionTexts.AdminCommands COMMANDS = new AdminSectionTexts.AdminCommands();
        public AdminUnlink UNLINK = new AdminUnlink();
        public AdminUnregister UNREGISTER = new AdminUnregister();
        public AdminChangepassword CHANGEPASSWORD = new AdminChangepassword();
        public AdminForcelogin FORCELOGIN = new AdminForcelogin();
        public AdminForceregister FORCEREGISTER = new AdminForceregister();
        public AdminForcepremium FORCEPREMIUM = new AdminForcepremium();
        public AdminMigrate MIGRATE = new AdminMigrate();
        public ScoutTexts SCOUT = new ScoutTexts();
        public PresenceTexts PRESENCE = new PresenceTexts();
        public AdminBroadcast BROADCAST = new AdminBroadcast();
        public AdminSectionTexts.AdminInfo INFO = new AdminSectionTexts.AdminInfo();
        public AdminSectionTexts.AdminIp IP = new AdminSectionTexts.AdminIp();
        public AdminSectionTexts.AdminAlts ALTS = new AdminSectionTexts.AdminAlts();
        public AuditTexts AUDIT = new AuditTexts();
        public PrefsTexts PREFS = new PrefsTexts();
        public AdminLimbo LIMBO = new AdminLimbo();
        public AdminFiles FILES = new AdminFiles();
        public AdminSectionTexts.AdminUnlock UNLOCK = new AdminSectionTexts.AdminUnlock();
        public AdminFreeze FREEZE = new AdminFreeze();
        public AdminSectionTexts.AdminBackup BACKUP = new AdminSectionTexts.AdminBackup();

        public static final class AdminUnlink {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                NOTHING = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#A7F3D0>{player}</color><color:#FFFFFF> has "
                        + "nothing linked.</color></color>");
                ENTRY = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#A7F3D0>{player}</color><color:#C2CBD3>  "
                        + "{service}</color> <color:#69747E>↳</color> <color:#A7F3D0>{account}</color><color:#69747E>  "
                        + "/auth unlink {player} {id}</color></color>");
                DONE = Message.of(
                    "  <color:#9EFC65>✔</color>  <color:#EFFFF2><color:#FFFFFF>{service} unlinked from "
                        + "</color><color:#A7F3D0>{player}</color></color>");
            }

            public Message NOTHING = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#FFFFFF>У "
                    + "</color><color:#A7F3D0>{player}</color><color:#FFFFFF> нет таких привязок.</color></color>");
            public Message ENTRY = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#A7F3D0>{player}</color><color:#C2CBD3>  "
                    + "{service}</color> <color:#69747E>↳</color> <color:#A7F3D0>{account}</color><color:#69747E>  "
                    + "/auth unlink {player} {id}</color></color>");
            public Message DONE = Message.of(
                "  <color:#9EFC65>✔</color>  <color:#EFFFF2><color:#FFFFFF>{service} отвязан от "
                    + "</color><color:#A7F3D0>{player}</color></color>");
        }

        public static final class AdminUnregister {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                SUCCESS = Message.of(
                    "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Account "
                        + "<color:#A7F3D0>{player}</color><color:#FFFFFF> was deleted.</color></color>");
            }

            public Message SUCCESS = Message.of(
                "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Аккаунт игрока "
                    + "<color:#A7F3D0>{player}</color><color:#FFFFFF> удалён.</color></color>");
        }

        public static final class AdminChangepassword {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                SUCCESS = Message.of(
                    "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Password for "
                        + "<color:#A7F3D0>{player}</color><color:#FFFFFF> was changed.</color></color>");
            }

            public Message SUCCESS = Message.of(
                "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Пароль игрока "
                    + "<color:#A7F3D0>{player}</color><color:#FFFFFF> изменён.</color></color>");
        }

        public static final class AdminForcelogin {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                SUCCESS = Message.of(
                    "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Player "
                        + "<color:#A7F3D0>{player}</color><color:#FFFFFF> was force-authenticated.</color></color>");
            }

            public Message SUCCESS = Message.of(
                "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Игрок <color:#A7F3D0>{player}</color><color:#FFFFFF> "
                    + "принудительно авторизован.</color></color>");
        }

        public static final class AdminForceregister {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                SUCCESS = Message.of(
                    "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Account "
                        + "<color:#A7F3D0>{player}</color><color:#FFFFFF> was registered.</color></color>");
            }

            public Message SUCCESS = Message.of(
                "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Аккаунт игрока "
                    + "<color:#A7F3D0>{player}</color><color:#FFFFFF> зарегистрирован.</color></color>");
        }

        public static final class AdminForcepremium {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                SUCCESS = Message.of(
                    "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Premium mode for "
                        + "<color:#A7F3D0>{player}</color><color:#FFFFFF> was changed.</color></color>");
            }

            public Message SUCCESS = Message.of(
                "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Вход по лицензии для "
                    + "<color:#A7F3D0>{player}</color><color:#FFFFFF> изменён.</color></color>");
        }

        public static final class AdminMigrate {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                SUCCESS = Message.of(
                    "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Imported accounts <color:#69747E>↳</color> "
                        + "<color:#A7F3D0><bold>{count}</bold></color></color>");
                ERROR = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFEDED>Database migration failed.</color>");
                CHECKED = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>Dry run, nothing written. Would import "
                    + "<color:#A7F3D0>{count}</color></color>");
                DETAILS = Message.of("     <color:#69747E>already here {existing} · without password {nopassword} · "
                    + "unreadable {failed}</color>");
            }

            public Message SUCCESS = Message.of(
                "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Перенесено аккаунтов <color:#69747E>↳</color> "
                    + "<color:#A7F3D0><bold>{count}</bold></color></color>");
            public Message ERROR = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFEDED>Не удалось перенести базу данных.</color>");
            public Message CHECKED = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>Пробный прогон, ничего не записано. "
                + "Перенеслось бы <color:#A7F3D0>{count}</color></color>");
            public Message DETAILS = Message.of("     <color:#69747E>уже есть {existing} · без пароля {nopassword} · "
                + "не прочитаны {failed}</color>");
        }

        public static final class AdminBroadcast {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                SUCCESS = Message.of("  <color:#9EFC65>✔</color>  <color:#EFFFF2>Announcement sent to all players.</color>");
            }

            public Message SUCCESS = Message.of("  <color:#9EFC65>✔</color>  <color:#EFFFF2>Объявление отправлено всем игрокам.</color>");
        }

        public static final class AdminLimbo {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                STATUS = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF>Embedded server <color:#A7F3D0>{type}</color> "
                        + "<color:#69747E>↳</color> <color:#69747E>{address} · {state}</color></color>");
                OFF = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>The embedded server is disabled.</color>");
                RESTARTING = Message.of("  <color:#9EFC65>✔</color>  <color:#EFFFF2>Restarting the embedded server.</color>");
            }

            public Message STATUS = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#FFFFFF>Встроенный сервер "
                    + "</color><color:#A7F3D0>{type}</color> <color:#69747E>↳</color> <color:#69747E>{address} · "
                    + "{state}</color></color>");
            public Message OFF = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>Встроенный сервер выключен.</color>");
            public Message RESTARTING = Message.of("  <color:#9EFC65>✔</color>  <color:#EFFFF2>Перезапускаю встроенный сервер.</color>");
        }

        public static final class AdminFiles {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                HEADER = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF>Settings files <color:#69747E>↳</color> "
                        + "<color:#69747E>{folder}</color></color>");
                TEXTS = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>Texts for players:</color>");
                LINE = Message.of("<color:#FFFFFF> {file}</color> <color:#69747E>↳</color> <color:#69747E>{description}</color>");
                MISSING = Message.of(
                    "  <color:#FFB347>⚠</color>  <color:#FFF4E3>{file} <color:#69747E>↳</color> "
                        + "<color:#69747E>{description} · missing, will be created on reload</color></color>");
            }

            public Message HEADER = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#FFFFFF>Файлы настроек</color> "
                    + "<color:#69747E>↳</color> <color:#69747E>{folder}</color></color>");
            public Message TEXTS = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>Тексты для игроков:</color>");
            public Message LINE = Message.of("<color:#FFFFFF> {file}</color> <color:#69747E>↳</color> <color:#69747E>{description}</color>");
            public Message MISSING = Message.of(
                "  <color:#FFB347>⚠</color>  <color:#FFF4E3>{file} <color:#69747E>↳</color> "
                    + "<color:#69747E>{description} · файла нет, создастся при перезагрузке</color></color>");
        }

        public static final class AdminFreeze {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                FROZEN = Message.of(
                    "  <color:#9EFC65>✔</color>  <color:#EFFFF2><color:#A7F3D0>{target}</color><color:#FFFFFF> is "
                        + "frozen: nobody can log in.</color></color>");
                UNFROZEN = Message.of(
                    "  <color:#9EFC65>✔</color>  <color:#EFFFF2><color:#A7F3D0>{target}</color><color:#FFFFFF> is "
                        + "unfrozen.</color></color>");
                NOT_FROZEN = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#A7F3D0>{target}</color><color:#FFFFFF> was "
                        + "not frozen.</color></color>");
                USAGE = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#FFFFFF>/pnauth freeze|unfreeze "
                        + "<player></color></color>");
            }

            public Message FROZEN = Message.of(
                "  <color:#9EFC65>✔</color>  <color:#EFFFF2><color:#A7F3D0>{target}</color><color:#FFFFFF> "
                    + "заморожен: войти нельзя.</color></color>");
            public Message UNFROZEN = Message.of(
                "  <color:#9EFC65>✔</color>  <color:#EFFFF2><color:#A7F3D0>{target}</color><color:#FFFFFF> "
                    + "разморожен.</color></color>");
            public Message NOT_FROZEN = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#A7F3D0>{target}</color><color:#FFFFFF> не "
                    + "был заморожен.</color></color>");
            public Message USAGE = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#FFFFFF>/pnauth freeze|unfreeze "
                    + "<игрок></color></color>");
        }

    }

    public static final class Broadcast {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            MESSAGE = Message.of(
                "  <color:#FFB347>✦</color>  "
                    + "<color:#FFFFFF><gradient:#FFB347:#FF772A><bold>Announcement</bold></gradient> "
                    + "<color:#69747E>↳</color> <color:#FFFFFF>{message}</color></color>");
        }

        public Message MESSAGE = Message.of(
            "  <color:#FFB347>✦</color>  "
                + "<color:#FFFFFF><gradient:#FFB347:#FF772A><bold>Объявление</bold></gradient> "
                + "<color:#69747E>↳</color> <color:#FFFFFF>{message}</color></color>");
    }

    public static final class Config {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            RELOAD.english();
        }

        public ConfigReload RELOAD = new ConfigReload();

        public static final class ConfigReload {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                SUCCESS = Message.of("  <color:#9EFC65>✔</color>  <color:#EFFFF2>Configuration reloaded.</color>");
                INVALID = Message.of(
                    "  <color:#FF8A8A>✖</color>  <color:#FFEDED>Configuration was not reloaded "
                        + "<color:#69747E>↳</color> <color:#C2CBD3>{error}</color></color>");
                FAILED = Message.of(
                    "  <color:#FF8A8A>✖</color>  <color:#FFEDED>Could not apply configuration "
                        + "<color:#69747E>↳</color> <color:#C2CBD3>{error}</color></color>");
                RESTART_REQUIRED = Message.of(
                    "  <color:#FFB347>⚠</color>  <color:#FFF4E3>Section "
                        + "<color:#A7F3D0>{section}</color><color:#FFFFFF> needs a proxy restart.</color></color>");
            }

            public Message SUCCESS = Message.of("  <color:#9EFC65>✔</color>  <color:#EFFFF2>Конфигурация перезагружена.</color>");
            public Message INVALID = Message.of(
                "  <color:#FF8A8A>✖</color>  <color:#FFEDED>Конфигурация не перезагружена "
                    + "<color:#69747E>↳</color> <color:#C2CBD3>{error}</color></color>");
            public Message FAILED = Message.of(
                "  <color:#FF8A8A>✖</color>  <color:#FFEDED>Не удалось применить конфигурацию "
                    + "<color:#69747E>↳</color> <color:#C2CBD3>{error}</color></color>");
            public Message RESTART_REQUIRED = Message.of(
                "  <color:#FFB347>⚠</color>  <color:#FFF4E3>Раздел "
                    + "<color:#A7F3D0>{section}</color><color:#FFFFFF> требует перезапуска прокси.</color></color>");
        }
    }
}
