package ru.privatenull.pnauth.message;

/**
 * Все тексты pnAuth как константы: {@code Messages.ADMIN.BACKUP.DISABLED.text()}.
 * Опечатка не соберётся. Новый текст получает здесь поле, за этим следит {@code MessagesTest}.
 */
public final class Messages {
    private static volatile AuthMessages current;

    private Messages() {
    }

    /** Какими текстами отвечать: ставится при запуске и после перезагрузки. */
    public static void use(AuthMessages messages) {
        current = messages;
    }

    static AuthMessages current() {
        AuthMessages messages = current;
        if (messages == null) {
            throw new IllegalStateException("Тексты pnAuth ещё не загружены");
        }
        return messages;
    }

    public static final Message ONLY_PLAYER = new Message("only-player");
    public static final Message OPERATION_ERROR = new Message("operation-error");
    public static final Message NO_PERMISSION = new Message("no-permission");
    public static final Message COMMAND_COOLDOWN = new Message("command-cooldown");
    public static final Message PLAYER_NOT_FOUND = new Message("player-not-found");
    public static final Message HELP = new Message("help");
    public static final Message ADMIN_HELP = new Message("admin-help");

    public static final class USAGE {
        public static final Message REGISTER = new Message("usage.register");
        public static final Message REGISTER_SINGLE = new Message("usage.register-single");
        public static final Message LOGIN = new Message("usage.login");
        public static final Message LOGOUT = new Message("usage.logout");
        public static final Message CHANGEPASSWORD = new Message("usage.changepassword");
        public static final Message STATUS = new Message("usage.status");
        public static final Message TOTP = new Message("usage.totp");
        public static final Message UNREGISTER = new Message("usage.unregister");
        public static final Message PREMIUM = new Message("usage.premium");
        public static final Message UI = new Message("usage.ui");
    }

    public static final class PROMPT {
        public static final Message UNREGISTERED = new Message("prompt.unregistered");
        public static final Message UNAUTHENTICATED = new Message("prompt.unauthenticated");
        public static final Message AUTHENTICATED = new Message("prompt.authenticated");
        public static final Message NOT_LOADED = new Message("prompt.not_loaded");
        public static final Message TOTP_PENDING = new Message("prompt.totp_pending");
        public static final Message HOW_CHAT_REGISTER = new Message("prompt.how_chat_register");
        public static final Message HOW_CHAT_LOGIN = new Message("prompt.how_chat_login");
        public static final Message HOW_COMMAND_REGISTER = new Message("prompt.how_command_register");
        public static final Message HOW_COMMAND_LOGIN = new Message("prompt.how_command_login");
        public static final Message REPEAT_PASSWORD = new Message("prompt.repeat_password");
    }

    public static final class STEPS {
        public static final Message GREETING = new Message("steps.greeting");
        public static final Message TIME = new Message("steps.time");
        public static final Message WELCOME_NEW = new Message("steps.welcome_new");
        public static final Message WELCOME_BACK = new Message("steps.welcome_back");

        public static final class ERROR {
            public static final class WRONG_PASSWORD {
                public static final Message TEXT = new Message("steps.error.wrong_password.text");
                public static final Message ADVICE = new Message("steps.error.wrong_password.advice");
            }

            public static final class LOCKED {
                public static final Message TEXT = new Message("steps.error.locked.text");
                public static final Message ADVICE = new Message("steps.error.locked.advice");
            }

            public static final class PASSWORDS_MISMATCH {
                public static final Message TEXT = new Message("steps.error.passwords_mismatch.text");
                public static final Message ADVICE = new Message("steps.error.passwords_mismatch.advice");
            }

            public static final class PASSWORD_FORMAT {
                public static final Message TEXT = new Message("steps.error.password_format.text");
                public static final Message ADVICE = new Message("steps.error.password_format.advice");
            }

            public static final class PASSWORD_NAME {
                public static final Message TEXT = new Message("steps.error.password_name.text");
                public static final Message ADVICE = new Message("steps.error.password_name.advice");
            }

            public static final class PASSWORD_COMMON {
                public static final Message TEXT = new Message("steps.error.password_common.text");
                public static final Message ADVICE = new Message("steps.error.password_common.advice");
            }

            public static final class PASSWORD_LEAKED {
                public static final Message TEXT = new Message("steps.error.password_leaked.text");
                public static final Message ADVICE = new Message("steps.error.password_leaked.advice");
            }

            public static final class PASSWORD_ONLY_DIGITS {
                public static final Message TEXT = new Message("steps.error.password_only_digits.text");
                public static final Message ADVICE = new Message("steps.error.password_only_digits.advice");
            }

            public static final class PASSWORD_NEEDS_DIGITS {
                public static final Message TEXT = new Message("steps.error.password_needs_digits.text");
                public static final Message ADVICE = new Message("steps.error.password_needs_digits.advice");
            }

            public static final class PASSWORD_NEEDS_LETTERS {
                public static final Message TEXT = new Message("steps.error.password_needs_letters.text");
                public static final Message ADVICE = new Message("steps.error.password_needs_letters.advice");
            }

            public static final class TOTP_INVALID {
                public static final Message TEXT = new Message("steps.error.totp_invalid.text");
                public static final Message ADVICE = new Message("steps.error.totp_invalid.advice");
            }
        }

        public static final class BAR {
            public static final Message TEXT = new Message("steps.bar.text");
            public static final Message ERROR = new Message("steps.bar.error");

            public static final class PARTS {
                public static final Message DONE = new Message("steps.bar.parts.done");
                public static final Message CURRENT = new Message("steps.bar.parts.current");
                public static final Message LATER = new Message("steps.bar.parts.later");
                public static final Message SEPARATOR = new Message("steps.bar.parts.separator");
                public static final Message TIME = new Message("steps.bar.parts.time");
                public static final Message TIME_HURRY = new Message("steps.bar.parts.time_hurry");
            }
        }

        public static final class CARD {
            public static final Message DONE = new Message("steps.card.done");
            public static final Message CURRENT = new Message("steps.card.current");
            public static final Message FAILED = new Message("steps.card.failed");
            public static final Message LATER = new Message("steps.card.later");
            public static final Message HINT = new Message("steps.card.hint");
            public static final Message ERROR = new Message("steps.card.error");
            public static final Message ADVICE = new Message("steps.card.advice");
            public static final Message RESULT = new Message("steps.card.result");
            public static final Message RESULT_HINT = new Message("steps.card.result_hint");
            public static final Message TIME = new Message("steps.card.time");
            public static final Message TIME_HURRY = new Message("steps.card.time_hurry");
        }

        public static final class SCREEN {
            public static final Message TITLE = new Message("steps.screen.title");
            public static final Message SUBTITLE = new Message("steps.screen.subtitle");
            public static final Message ERROR_TITLE = new Message("steps.screen.error_title");
            public static final Message ERROR_SUBTITLE = new Message("steps.screen.error_subtitle");
        }

        public static final class REGISTER {
            public static final Message NAME = new Message("steps.register.name");
            public static final Message DONE = new Message("steps.register.done");
            public static final Message SHORT = new Message("steps.register.short");
            public static final Message HINT = new Message("steps.register.hint");
            public static final Message HINT_COMMAND = new Message("steps.register.hint_command");
        }

        public static final class REPEAT {
            public static final Message NAME = new Message("steps.repeat.name");
            public static final Message DONE = new Message("steps.repeat.done");
            public static final Message SHORT = new Message("steps.repeat.short");
            public static final Message HINT = new Message("steps.repeat.hint");
            public static final Message HINT_COMMAND = new Message("steps.repeat.hint_command");
        }

        public static final class LOGIN {
            public static final Message NAME = new Message("steps.login.name");
            public static final Message DONE = new Message("steps.login.done");
            public static final Message SHORT = new Message("steps.login.short");
            public static final Message HINT = new Message("steps.login.hint");
            public static final Message HINT_COMMAND = new Message("steps.login.hint_command");
        }

        public static final class TOTP {
            public static final Message NAME = new Message("steps.totp.name");
            public static final Message DONE = new Message("steps.totp.done");
            public static final Message SHORT = new Message("steps.totp.short");
            public static final Message HINT = new Message("steps.totp.hint");
            public static final Message HINT_COMMAND = new Message("steps.totp.hint_command");
        }

        public static final class JOIN {
            public static final Message NAME = new Message("steps.join.name");
            public static final Message DONE = new Message("steps.join.done");
            public static final Message SHORT = new Message("steps.join.short");
            public static final Message HINT = new Message("steps.join.hint");
            public static final Message HINT_COMMAND = new Message("steps.join.hint_command");
        }
    }

    public static final class WELCOME {
        public static final Message UNREGISTERED = new Message("welcome.unregistered");
        public static final Message UNAUTHENTICATED = new Message("welcome.unauthenticated");
    }

    public static final class RESULT {
        public static final Message SUCCESS = new Message("result.success");
        public static final Message ALREADY_REGISTERED = new Message("result.already_registered");
        public static final Message USERNAME_TAKEN = new Message("result.username_taken");
        public static final Message INVALID_USERNAME = new Message("result.invalid_username");
        public static final Message NOT_REGISTERED = new Message("result.not_registered");
        public static final Message ALREADY_AUTHENTICATED = new Message("result.already_authenticated");
        public static final Message NOT_AUTHENTICATED = new Message("result.not_authenticated");
        public static final Message NOT_JOINED = new Message("result.not_joined");
        public static final Message INVALID_PASSWORD = new Message("result.invalid_password");
        public static final Message PASSWORDS_DO_NOT_MATCH = new Message("result.passwords_do_not_match");
        public static final Message INVALID_PASSWORD_FORMAT = new Message("result.invalid_password_format");
        public static final Message PASSWORD_CONTAINS_USERNAME = new Message("result.password_contains_username");
        public static final Message PASSWORD_TOO_COMMON = new Message("result.password_too_common");
        public static final Message PASSWORD_LEAKED = new Message("result.password_leaked");
        public static final Message PASSWORD_ONLY_DIGITS = new Message("result.password_only_digits");
        public static final Message PASSWORD_NEEDS_DIGITS = new Message("result.password_needs_digits");
        public static final Message PASSWORD_NEEDS_LETTERS = new Message("result.password_needs_letters");
        public static final Message TOO_MANY_ATTEMPTS = new Message("result.too_many_attempts");
        public static final Message LOCKED_OUT = new Message("result.locked_out");
        public static final Message CHECKING = new Message("result.checking");
        public static final Message TOTP_REQUIRED = new Message("result.totp_required");
        public static final Message TOTP_INVALID = new Message("result.totp_invalid");
        public static final Message TOTP_ALREADY_ENABLED = new Message("result.totp_already_enabled");
        public static final Message TOTP_NOT_ENABLED = new Message("result.totp_not_enabled");
        public static final Message TOTP_ENABLED = new Message("result.totp_enabled");
        public static final Message TOTP_DISABLED = new Message("result.totp_disabled");
        public static final Message TOTP_SETUP_REQUIRED = new Message("result.totp_setup_required");
        public static final Message RECOVERY_CODE_INVALID = new Message("result.recovery_code_invalid");
        public static final Message DIALOG_PREFERENCE_UPDATED = new Message("result.dialog_preference_updated");
        public static final Message DIALOG_PREFERENCE_DISABLED = new Message("result.dialog_preference_disabled");
        public static final Message OPERATION_DENIED = new Message("result.operation_denied");
        public static final Message ADDITIONAL_VERIFICATION_REQUIRED = new Message("result.additional_verification_required");
    }

    public static final class SECURITY {
        public static final Message ALERT = new Message("security.alert");
        public static final Message ALERT_HIDDEN = new Message("security.alert_hidden");
        public static final Message LINE_HIDDEN = new Message("security.line_hidden");
        public static final Message LINE_SEEN_HIDDEN = new Message("security.line_seen_hidden");
        public static final Message REVEAL = new Message("security.reveal");
        public static final Message CONCEAL = new Message("security.conceal");
        public static final Message SHOWN = new Message("security.shown");
        public static final Message HIDDEN = new Message("security.hidden");
        public static final Message HEADER = new Message("security.header");
        public static final Message LINE = new Message("security.line");
        public static final Message LINE_SEEN = new Message("security.line_seen");
        public static final Message ACTIONS = new Message("security.actions");
        public static final Message EMPTY = new Message("security.empty");
        public static final Message ACKNOWLEDGED = new Message("security.acknowledged");
        public static final Message UNKNOWN_PLAYER = new Message("security.unknown_player");
        public static final Message PASSWORD = new Message("security.password");
        public static final Message CODE = new Message("security.code");
        public static final Message DENIED = new Message("security.denied");
    }

    public static final class VERIFICATION {
        public static final Message APPROVED = new Message("verification.approved");
        public static final Message DENIED = new Message("verification.denied");
        public static final Message BAR = new Message("verification.bar");
        public static final Message HEADING = new Message("verification.heading");
        public static final Message PASSWORD = new Message("verification.password");
        public static final Message STEP = new Message("verification.step");
        public static final Message HINT = new Message("verification.hint");
        public static final Message TIME = new Message("verification.time");
        public static final Message STILL_WAITING = new Message("verification.still_waiting");
        public static final Message REJECTED = new Message("verification.rejected");
        public static final Message EXPIRED = new Message("verification.expired");
    }

    public static final class STATUS {
        public static final Message AUTHENTICATED = new Message("status.authenticated");
        public static final Message UNAUTHENTICATED = new Message("status.unauthenticated");
        public static final Message UNREGISTERED = new Message("status.unregistered");
        public static final Message NOT_LOADED = new Message("status.not_loaded");
    }

    public static final class ACCESS {
        public static final Message BLOCKED = new Message("access.blocked");
        public static final Message AUTH_SERVER_MISSING = new Message("access.auth_server_missing");
        public static final Message DATABASE = new Message("access.database");
        public static final Message ALREADY_ONLINE = new Message("access.already_online");
        public static final Message IP_ONLINE_LIMIT = new Message("access.ip_online_limit");
        public static final Message IP_REGISTERED_LIMIT = new Message("access.ip_registered_limit");
        public static final Message IP_REGISTERED_LIMIT_ACCOUNTS = new Message("access.ip_registered_limit_accounts");
        public static final Message BACKEND_MISSING = new Message("access.backend_missing");
        public static final Message BACKEND_OLD_CLIENT = new Message("access.backend_old_client");
        public static final Message BACKEND_NEW_CLIENT = new Message("access.backend_new_client");
        public static final Message BACKEND_FULL = new Message("access.backend_full");
        public static final Message BACKEND_REFUSED = new Message("access.backend_refused");
        public static final Message BANNED = new Message("access.banned");
        public static final Message REJOIN_DELAY = new Message("access.rejoin_delay");
        public static final Message LOCKED = new Message("access.locked");
        public static final Message FROZEN = new Message("access.frozen");
        public static final Message INVALID_NAME = new Message("access.invalid_name");
        public static final Message WRONG_NAME_CASE = new Message("access.wrong_name_case");
    }

    public static final class ADMIN {
        public static final Message USAGE = new Message("admin.usage");

        public static final class COMMANDS {
            public static final Message UNLINK = new Message("admin.commands.unlink");
            public static final Message UNREGISTER = new Message("admin.commands.unregister");
            public static final Message CHANGEPASSWORD = new Message("admin.commands.changepassword");
            public static final Message FORCELOGIN = new Message("admin.commands.forcelogin");
            public static final Message FORCEREGISTER = new Message("admin.commands.forceregister");
            public static final Message FORCEPREMIUM = new Message("admin.commands.forcepremium");
            public static final Message MIGRATE = new Message("admin.commands.migrate");
            public static final Message BROADCAST = new Message("admin.commands.broadcast");
            public static final Message INFO = new Message("admin.commands.info");
            public static final Message IP = new Message("admin.commands.ip");
            public static final Message BACKUP = new Message("admin.commands.backup");
            public static final Message UNLOCK = new Message("admin.commands.unlock");
            public static final Message LIMBO = new Message("admin.commands.limbo");
        }

        public static final class UNLINK {
            public static final Message NOTHING = new Message("admin.unlink.nothing");
            public static final Message ENTRY = new Message("admin.unlink.entry");
            public static final Message DONE = new Message("admin.unlink.done");
        }

        public static final class UNREGISTER {
            public static final Message SUCCESS = new Message("admin.unregister.success");
        }

        public static final class CHANGEPASSWORD {
            public static final Message SUCCESS = new Message("admin.changepassword.success");
        }

        public static final class FORCELOGIN {
            public static final Message SUCCESS = new Message("admin.forcelogin.success");
        }

        public static final class FORCEREGISTER {
            public static final Message SUCCESS = new Message("admin.forceregister.success");
        }

        public static final class FORCEPREMIUM {
            public static final Message SUCCESS = new Message("admin.forcepremium.success");
        }

        public static final class MIGRATE {
            public static final Message SUCCESS = new Message("admin.migrate.success");
            public static final Message ERROR = new Message("admin.migrate.error");
        }

        public static final class BROADCAST {
            public static final Message SUCCESS = new Message("admin.broadcast.success");
        }

        public static final class INFO {
            public static final Message HEADER = new Message("admin.info.header");
            public static final Message STATE_AUTHENTICATED = new Message("admin.info.state_authenticated");
            public static final Message STATE_WAITING = new Message("admin.info.state_waiting");
            public static final Message STATE_OFFLINE = new Message("admin.info.state_offline");
            public static final Message UUID = new Message("admin.info.uuid");
            public static final Message REGISTERED = new Message("admin.info.registered");
            public static final Message LAST_LOGIN = new Message("admin.info.last_login");
            public static final Message PROTECTION = new Message("admin.info.protection");
            public static final Message LINKS = new Message("admin.info.links");
            public static final Message SAME_IP = new Message("admin.info.same_ip");
            public static final Message BLOCKS = new Message("admin.info.blocks");
            public static final Message ACTIONS = new Message("admin.info.actions");
            public static final Message YES = new Message("admin.info.yes");
            public static final Message NO = new Message("admin.info.no");
            public static final Message ON = new Message("admin.info.on");
            public static final Message OFF = new Message("admin.info.off");
            public static final Message NEVER = new Message("admin.info.never");
            public static final Message NONE = new Message("admin.info.none");
        }

        public static final class IP {
            public static final Message HEADER = new Message("admin.ip.header");
            public static final Message ENTRY = new Message("admin.ip.entry");
            public static final Message REGISTERED_HERE = new Message("admin.ip.registered_here");
            public static final Message LOGGED_HERE = new Message("admin.ip.logged_here");
            public static final Message BOTH = new Message("admin.ip.both");
            public static final Message EMPTY = new Message("admin.ip.empty");
        }

        public static final class ALTS {
            public static final Message REGISTERED = new Message("admin.alts.registered");
            public static final Message BLOCKED = new Message("admin.alts.blocked");
            public static final Message ON = new Message("admin.alts.on");
            public static final Message OFF = new Message("admin.alts.off");
        }

        public static final class LIMBO {
            public static final Message STATUS = new Message("admin.limbo.status");
            public static final Message OFF = new Message("admin.limbo.off");
            public static final Message RESTARTING = new Message("admin.limbo.restarting");
        }

        public static final class FILES {
            public static final Message HEADER = new Message("admin.files.header");
            public static final Message TEXTS = new Message("admin.files.texts");
            public static final Message LINE = new Message("admin.files.line");
            public static final Message MISSING = new Message("admin.files.missing");
        }

        public static final class UNLOCK {
            public static final Message DONE = new Message("admin.unlock.done");
            public static final Message NOTHING = new Message("admin.unlock.nothing");
            public static final Message REJOIN = new Message("admin.unlock.rejoin");
            public static final Message LOCKOUT = new Message("admin.unlock.lockout");
            public static final Message BAN = new Message("admin.unlock.ban");
            public static final Message CAPTCHA = new Message("admin.unlock.captcha");
            public static final Message CAPTCHA_ENTRY = new Message("admin.unlock.captcha_entry");
        }

        public static final class FREEZE {
            public static final Message FROZEN = new Message("admin.freeze.frozen");
            public static final Message UNFROZEN = new Message("admin.freeze.unfrozen");
            public static final Message NOT_FROZEN = new Message("admin.freeze.not_frozen");
            public static final Message USAGE = new Message("admin.freeze.usage");
        }

        public static final class BACKUP {
            public static final Message CREATED = new Message("admin.backup.created");
            public static final Message HEADER = new Message("admin.backup.header");
            public static final Message ENTRY = new Message("admin.backup.entry");
            public static final Message EMPTY = new Message("admin.backup.empty");
            public static final Message RESTORED = new Message("admin.backup.restored");
            public static final Message NOT_FOUND = new Message("admin.backup.not_found");
            public static final Message ERROR = new Message("admin.backup.error");
            public static final Message DISABLED = new Message("admin.backup.disabled");
        }
    }

    public static final class LOGOUT {
        public static final Message DISCONNECT = new Message("logout.disconnect");
    }

    public static final class UNREGISTER {
        public static final Message DISCONNECT = new Message("unregister.disconnect");
    }

    public static final class TOTP {
        public static final Message SECRET = new Message("totp.secret");
        public static final Message URI = new Message("totp.uri");
        public static final Message RECOVERY = new Message("totp.recovery");
        public static final Message CONFIRM = new Message("totp.confirm");
    }

    public static final class DIALOG {
        public static final Message ERROR = new Message("dialog.error");

        public static final class REGISTER {
            public static final Message TITLE = new Message("dialog.register.title");
            public static final Message DESCRIPTION = new Message("dialog.register.description");
            public static final Message PASSWORD = new Message("dialog.register.password");
            public static final Message REPEAT = new Message("dialog.register.repeat");
            public static final Message BUTTON = new Message("dialog.register.button");
        }

        public static final class LOGIN {
            public static final Message TITLE = new Message("dialog.login.title");
            public static final Message DESCRIPTION = new Message("dialog.login.description");
            public static final Message PASSWORD = new Message("dialog.login.password");
            public static final Message BUTTON = new Message("dialog.login.button");
        }
    }

    public static final class REMINDER {
        public static final Message LOGIN = new Message("reminder.login");
        public static final Message REGISTER = new Message("reminder.register");
        public static final Message URGENT = new Message("reminder.urgent");
    }

    public static final class KICK {
        public static final Message TIMEOUT = new Message("kick.timeout");
        public static final Message LOCKED = new Message("kick.locked");
        public static final Message FROZEN = new Message("kick.frozen");
        public static final Message DENIED = new Message("kick.denied");
        public static final Message EXPIRED = new Message("kick.expired");
    }

    public static final class SCREEN {
        public static final class PROCESSING {
            public static final Message SPEED = new Message("screen.processing.speed");
            public static final Message TITLE = new Message("screen.processing.title");
            public static final Message SUBTITLE_SPEED = new Message("screen.processing.subtitle-speed");
            public static final Message SUBTITLE = new Message("screen.processing.subtitle");
        }

        public static final class PROCESSING_CODE {
            public static final Message SPEED = new Message("screen.processing-code.speed");
            public static final Message TITLE = new Message("screen.processing-code.title");
            public static final Message SUBTITLE_SPEED = new Message("screen.processing-code.subtitle-speed");
            public static final Message SUBTITLE = new Message("screen.processing-code.subtitle");
        }

        public static final class LOGIN_SUCCESS {
            public static final Message TITLE = new Message("screen.login-success.title");
            public static final Message SUBTITLE = new Message("screen.login-success.subtitle");
        }

        public static final class REGISTER_SUCCESS {
            public static final Message TITLE = new Message("screen.register-success.title");
            public static final Message SUBTITLE = new Message("screen.register-success.subtitle");
        }

        public static final class ERROR {
            public static final Message TITLE = new Message("screen.error.title");
            public static final Message SUBTITLE = new Message("screen.error.subtitle");
        }

        public static final class WAITING {
            public static final Message TITLE = new Message("screen.waiting.title");
            public static final Message SUBTITLE = new Message("screen.waiting.subtitle");
        }

        public static final class CAPTCHA {
            public static final Message TITLE = new Message("screen.captcha.title");
            public static final Message SUBTITLE = new Message("screen.captcha.subtitle");
        }

        public static final class VERIFICATION {
            public static final Message TITLE = new Message("screen.verification.title");
            public static final Message SUBTITLE = new Message("screen.verification.subtitle");
        }
    }

    public static final class DISPLAY {
        public static final Message ACTIONBAR = new Message("display.actionbar");
        public static final Message BOSSBAR = new Message("display.bossbar");
        public static final Message BOSSBAR_REGISTER = new Message("display.bossbar-register");
        public static final Message BOSSBAR_LOGIN = new Message("display.bossbar-login");
    }

    public static final class CAPTCHA {
        public static final Message QUESTION = new Message("captcha.question");
        public static final Message MAP_CODE = new Message("captcha.map_code");
        public static final Message MAP_MATH = new Message("captcha.map_math");
        public static final Message HINT_TYPE = new Message("captcha.hint_type");
        public static final Message HINT_OTHER = new Message("captcha.hint_other");
        public static final Message BLOCKED = new Message("captcha.blocked");
        public static final Message ATTEMPTS_LEFT = new Message("captcha.attempts_left");
        public static final Message QUESTION_CODE = new Message("captcha.question_code");
        public static final Message QUESTION_SEQUENCE = new Message("captcha.question_sequence");
        public static final Message SUCCESS = new Message("captcha.success");
        public static final Message INVALID = new Message("captcha.invalid");
        public static final Message EXPIRED = new Message("captcha.expired");
        public static final Message RETRY = new Message("captcha.retry");
    }

    public static final class SESSION {
        public static final Message RESTORED = new Message("session.restored");
        public static final Message CLIENT_CHANGED = new Message("session.client_changed");
        public static final Message CLIENT_TOTP = new Message("session.client_totp");
    }

    public static final class AUTH {
        public static final Message SUCCESS = new Message("auth.success");
        public static final Message REGISTERED = new Message("auth.registered");
        public static final Message WRONG_PASSWORD = new Message("auth.wrong_password");
        public static final Message PASSWORDS_MISMATCH = new Message("auth.passwords_mismatch");
        public static final Message PASSWORD_NAME = new Message("auth.password_name");
        public static final Message PASSWORD_COMMON = new Message("auth.password_common");
        public static final Message PASSWORD_LEAKED = new Message("auth.password_leaked");
        public static final Message PASSWORD_LEAKED_LOGIN = new Message("auth.password_leaked_login");
        public static final Message PASSWORD_ONLY_DIGITS = new Message("auth.password_only_digits");
        public static final Message PASSWORD_NEEDS_DIGITS = new Message("auth.password_needs_digits");
        public static final Message PASSWORD_NEEDS_LETTERS = new Message("auth.password_needs_letters");
        public static final Message PASSWORD_FORMAT = new Message("auth.password_format");
        public static final Message LOCKED = new Message("auth.locked");
    }

    public static final class VIEW {
        public static final Message TO_COMPACT = new Message("view.to_compact");
        public static final Message TO_FULL = new Message("view.to_full");
        public static final Message SAVED = new Message("view.saved");
    }

    public static final class LINK {
        public static final Message CODE = new Message("link.code");
        public static final Message CONFIRM = new Message("link.confirm");
        public static final Message DONE = new Message("link.done");
        public static final Message WAITING = new Message("link.waiting");
        public static final Message STATUS_LINKED = new Message("link.status_linked");
        public static final Message STATUS_FREE = new Message("link.status_free");
        public static final Message STATUS_LOCKED = new Message("link.status_locked");
        public static final Message UNLINK_IN_BOT = new Message("link.unlink_in_bot");
        public static final Message UNLINK_BY_ADMIN = new Message("link.unlink_by_admin");
        public static final Message DISABLED = new Message("link.disabled");
        public static final Message STARTING = new Message("link.starting");
        public static final Message NO_PENDING = new Message("link.no_pending");
        public static final Message DENIED = new Message("link.denied");
        public static final Message CANCELLED = new Message("link.cancelled");
        public static final Message REMOVED = new Message("link.removed");
        public static final Message REMINDER = new Message("link.reminder");
        public static final Message REQUIRED_SERVER = new Message("link.required_server");
        public static final Message NOT_LINKED = new Message("link.not_linked");
        public static final Message USAGE = new Message("link.usage");
        public static final Message KICKED = new Message("link.kicked");
    }

    public static final class BROADCAST {
        public static final Message MESSAGE = new Message("broadcast.message");
    }

    public static final class CONFIG {
        public static final class RELOAD {
            public static final Message SUCCESS = new Message("config.reload.success");
            public static final Message INVALID = new Message("config.reload.invalid");
            public static final Message FAILED = new Message("config.reload.failed");
            public static final Message RESTART_REQUIRED = new Message("config.reload.restart-required");
        }
    }
}
