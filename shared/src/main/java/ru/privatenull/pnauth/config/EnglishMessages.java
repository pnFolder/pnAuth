package ru.privatenull.pnauth.config;

import static ru.privatenull.pnauth.config.MessageStyle.*;

import java.util.List;
import java.util.Set;

/** Встроенные тексты на английском. */
final class EnglishMessages {
    private EnglishMessages() {
    }

    static AuthMessagesYamlConfig create() {
        AuthMessagesYamlConfig c = new AuthMessagesYamlConfig();
        Lang l = new Lang(press("LMB", "Insert into chat"), press("LMB", "Copy"));
        String use = "Usage:";

        c.onlyPlayer = err("This command is available only to players.");
        c.operationError = err("The authentication operation could not be completed.");
        c.noPermission = err("You do not have permission.");
        c.commandCooldown = warn("Not so fast, try again in " + v("{duration}") + ".");
        c.playerNotFound = err("Player not found.");
        c.help = List.of(
                helpHeader("Account commands", "click to insert"),
                helpLine("/register", "<password> <repeat>", "create an account", "/register ", l),
                helpLine("/login", "<password>", "sign in", "/login ", l),
                helpLine("/logout", "", "end the session", "/logout", l),
                helpLine("/changepassword", "<old> <new>", "change password", "/changepassword ", l),
                helpLine("/totp", "<enable|verify|disable>", "two-factor protection", "/totp ", l),
                helpLine("/status", "", "account status", "/status", l),
                " " + arrow() + c(SOFT, "Click a command to insert it into chat")
        );

        c.usage.register = usage(use, cmd("/register", "<password> <repeat>", "/register ", "Create an account", l));
        c.usage.registerSingle = usage(use, cmd("/register", "<password>", "/register ", "Create an account", l));
        c.usage.login = usage(use, cmd("/login", "<password>", "/login ", "Sign in to your account", l));
        c.usage.logout = usage(use, cmd("/logout", "", "/logout", "End the current session", l));
        c.usage.changepassword = usage(use, cmd("/changepassword", "<old> <new>", "/changepassword ", "Change your password", l));
        c.usage.status = usage(use, cmd("/status", "", "/status", "Show account status", l));
        c.usage.totp = usage(use, cmd("/totp", "enable <password> | verify <code> | disable <password> <code>", "/totp ", "Two-factor protection", l));
        c.usage.unregister = usage(use, cmd("/unregister", "<password>", "/unregister ", "Delete your account", l));
        c.usage.premium = usage(use, cmd("/premium", "", "/premium", "Toggle premium login", l));
        c.usage.ui = usage(use, cmd("/auth ui", "<auto|on|off>", "/auth ui ", "Login window mode", l));

        c.prompt.unregistered = info("Account is not registered" + arrow() + cmd("/register", "<password> <repeat>", "/register ", "Create an account", l));
        c.prompt.unauthenticated = info("Enter your password" + arrow() + cmd("/login", "<password>", "/login ", "Sign in to your account", l));
        c.prompt.authenticated = ok("You are authenticated.");
        c.prompt.notLoaded = warn("Your profile is still loading, try again in a moment.");
        c.prompt.totpPending = info("Enter your 2FA code" + arrow() + cmd("/totp verify", "<code>", "/totp verify ", "Confirm two-factor code", l));

        c.result.success = ok("Done.");
        c.result.alreadyRegistered = warn("This account is already registered.");
        c.result.usernameTaken = err("This username is already taken.");
        c.result.invalidUsername = err("The username is invalid.");
        c.result.notRegistered = err("The account is not registered.");
        c.result.alreadyAuthenticated = warn("You are already authenticated.");
        c.result.notAuthenticated = err("Log in first.");
        c.result.notJoined = warn("Your profile is not loaded yet, try again in a moment.");
        c.result.invalidPassword = err("Invalid password.");
        c.result.passwordsDoNotMatch = err("Passwords do not match.");
        c.result.invalidPasswordFormat = err("The password length is invalid.");
        c.result.passwordContainsUsername = err("The password must not contain your name.");
        c.result.passwordTooCommon = err("The password is too simple, choose a harder one.");
        c.result.passwordLeaked = err("This password is in public breach lists, choose another one.");
        c.result.passwordOnlyDigits = err("The password can't be digits only, add letters.");
        c.result.passwordNeedsDigits = err("The password needs more digits.");
        c.result.passwordNeedsLetters = err("The password needs more letters.");
        c.result.tooManyAttempts = err("Too many login attempts.");
        c.result.lockedOut = err("Login is temporarily locked. Try again later.");
        c.result.checking = info("Still checking, one moment.");
        c.result.totpRequired = info("Enter your two-factor code" + arrow() + cmd("/totp verify", "<code>", "/totp verify ", "Confirm two-factor code", l));
        c.result.totpInvalid = err("Invalid two-factor code.");
        c.result.totpAlreadyEnabled = warn("Two-factor protection is already enabled.");
        c.result.totpNotEnabled = err("Two-factor protection is not enabled.");
        c.result.totpEnabled = ok("Two-factor protection " + c(OK, "enabled") + c(TEXT, "."));
        c.result.totpDisabled = ok("Two-factor protection " + c(ERROR, "disabled") + c(TEXT, "."));
        c.result.totpSetupRequired = warn("Start setup first" + arrow() + cmd("/totp enable", "<password>", "/totp enable ", "Start two-factor setup", l));
        c.result.recoveryCodeInvalid = err("Invalid recovery code.");
        c.result.dialogPreferenceUpdated = ok("Login window preference updated.");
        c.result.dialogPreferenceDisabled = err("Players cannot change the login window preference.");
        c.result.operationDenied = err("This operation was denied by a security policy.");
        c.result.additionalVerificationRequired = info(c(COMMAND, "Additional verification required") + arrow() + c(SOFT, "check the linked service"));

        c.verification.waitingTitle = heading("Confirm your login");
        c.verification.waitingSubtitle = c(SOFT, "Open") + " " + c(VALUE, "<bold>{provider}</bold>") + " " + c(SOFT, "and press confirm");
        c.security.alert = cardText("", "  " + c("#FF8A8A", "●") + "  " + grad("#FF8A8A", "#FF5C7A", "<bold>Someone tried to get into your account</bold>"),
                "     " + c(SOFT, "wrong attempts: {count}  •  last: {date}"),
                "     " + c(SOFT_DIM, "↳ IP ") + c(VALUE, "{ip}") + "  " + pill("run_command", "/pnauth security hide", "#94A3B8", "🔒 Hide", "Date and IP show on hover only. Remembered"), "",
                "     " + pill("suggest_command", "/changepassword ", "#FFB347", "✎ Change password", "Type your old and new password") + " " + pill("run_command", "/pnauth security", "#67E8F9", "☰ History", "Who tried and when") + " " + pill("run_command", "/pnauth security ok", "#86EFAC", "✔ That was me", "Stop reminding about these attempts"), "");
        c.security.alertHidden = cardText("", "  " + c("#FF8A8A", "●") + "  " + grad("#FF8A8A", "#FF5C7A", "<bold>Someone tried to get into your account</bold>"),
                "     " + c(SOFT, "wrong attempts: {count}  •  last: ") + secret("••.•• ••:••", "When", "{date}"),
                "     " + c(SOFT_DIM, "↳ IP ") + secret("•••.•••.•••", "From where", "{ip}") + "  " + pill("run_command", "/pnauth security show", "#C4B5FD", "👁 Show", "Date and IP stay visible. Remembered"), "",
                "     " + pill("suggest_command", "/changepassword ", "#FFB347", "✎ Change password", "Type your old and new password") + " " + pill("run_command", "/pnauth security", "#67E8F9", "☰ History", "Who tried and when") + " " + pill("run_command", "/pnauth security ok", "#86EFAC", "✔ That was me", "Stop reminding about these attempts"), "");
        c.security.lineHidden = "  " + c("#FF8A8A", "●") + " " + secret("••.•• ••:••", "When", "{date}") + c(SOFT_DIM, "  ") + c(SOFT, "{what} ×{count}") + c(SOFT_DIM, "  IP ") + secret("•••.•••", "From where", "{ip}");
        c.security.lineSeenHidden = "  " + c(SOFT_DIM, "• ") + secret("••.•• ••:••", "When", "{date}") + c(SOFT_DIM, "  {what} ×{count}  IP ") + secret("•••.•••", "From where", "{ip}");
        c.security.reveal = "     " + pill("run_command", "/pnauth security show", "#C4B5FD", "👁 Show", "Date and IP stay visible. Remembered");
        c.security.conceal = "     " + pill("run_command", "/pnauth security hide", "#94A3B8", "🔒 Hide", "Date and IP show on hover only. Remembered");
        c.security.shown = ok("Date and IP are now always visible.");
        c.security.hidden = ok("Date and IP are hidden, hover to see them.");
        c.security.header = "\n  " + heading("Login attempts");
        c.security.line = "  " + c("#FF8A8A", "●") + " " + c(VALUE, "{date}") + c(SOFT_DIM, "  ") + c(SOFT, "{what} ×{count}") + c(SOFT_DIM, "  IP {ip}");
        c.security.lineSeen = "  " + c(SOFT_DIM, "• {date}  {what} ×{count}  IP {ip}");
        c.security.actions = "\n     " + pill("suggest_command", "/changepassword ", "#FFB347", "✎ Change password", "Type your old and new password") + " " + pill("run_command", "/pnauth security ok", "#86EFAC", "✔ That was me", "Stop reminding about these attempts");
        c.security.empty = ok("No failed attempts. Your account is calm.");
        c.security.acknowledged = ok("Noted. No more reminders.");
        c.security.unknownPlayer = err("No such account.");
        c.security.password = "wrong password";
        c.security.code = "wrong 2FA code";
        c.security.denied = "rejected in messenger";
        c.verification.approved = ok("Login confirmed. " + c(NAME, "Welcome!"));
        c.verification.denied = err("Confirmation denied" + arrow() + c(SOFT, "{reason}"));
        c.verification.bar = c("#C4B5FD", "Confirm the login in <bold>{service}</bold>") + c(SOFT_DIM, "  •  ") + c(VALUE, "{time}");
        c.verification.heading = grad("#67E8F9", "#A78BFA", "<bold>Almost there</bold>");
        c.verification.password = "Password";
        c.verification.step = "Confirm in {service}";
        c.verification.hint = "the bot has sent you a button";
        c.verification.time = "time to answer: {time}";
        c.verification.stillWaiting = note("#67E8F9", "#A78BFA", "Already waiting for {service}", "the request is in the bot, no need to repeat the password");
        c.verification.rejected = note("#FF8A8A", "#FF5C7A", "Login rejected in {service}", "if that was not you, change your password");
        c.verification.expired = note("#FFB347", "#FF772A", "Time to confirm is over", "enter the password again to get a new request");

        c.status.authenticated = status("Status", OK, "✔ authenticated");
        c.status.unauthenticated = status("Status", WARN, "login required");
        c.status.unregistered = status("Status", COMMAND, "registration required");
        c.status.notLoaded = status("Status", SOFT, "profile is loading");

        c.access.blocked = err("Authenticate first.");
        c.access.authServerMissing = kickCard("Authentication unavailable", "Authentication server not found: " + v("{server}"), "Please contact a server administrator");
        c.access.database = kickCard("Database error", "The database could not verify this connection.", "Try reconnecting in a moment");
        c.access.alreadyOnline = kickCard("Already playing", "This account is online through another proxy of the network.",
            "Just left? Wait half a minute and join again. Not you? Change your password.");
        c.access.locked = kickCard("Login locked", "The password was entered wrong too many times.", "Join again in " + v("{duration}") + ".");
        c.access.frozen = kickCard("Account frozen", "The owner froze this account in a messenger.", "Unfreeze it in the bot or ask the staff.");
        c.access.ipOnlineLimit = kickCard("Connection limit", "Too many accounts are already online from this IP.", "Disconnect another session before joining");
        c.access.ipRegisteredLimit = kickCard("Registration limit", "Too many accounts are registered from this IP.", "Contact support if you share this network");
        c.access.ipRegisteredLimitAccounts = kickCard("Registration limit", "Accounts already registered from this IP: " + v("{accounts}"), "Join with one of them or contact support");
        c.access.backendMissing = kickCard("Server unavailable", "The game server is not responding right now.", "Try again in a few moments");
        c.access.backendOldClient = kickCard("Update your game", "The server runs " + v("{server}") + ", you have " + v("{client}") + ".", "Pick a newer version in your launcher");
        c.access.backendNewClient = kickCard("Your version is too new", "The server runs " + v("{server}") + ", you have " + v("{client}") + ".", "Pick an older version in your launcher");
        c.access.backendFull = kickCard("Server is full", v("{online}") + " of " + v("{max}") + " players.", "Try again in a little while");
        c.access.backendRefused = kickCard("The server refused you", v("{reason}"), "If this is a mistake, contact the staff");
        c.access.banned = kickCard("Connection blocked", "This connection is temporarily blocked.", "Too many failed attempts, try again later");
        c.access.rejoinDelay = kickCard("Too fast", "You just left the server.", "Join again in " + v("{duration}"));
        c.access.invalidName = kickCard("Invalid nickname", "You are joining as " + v("{name}") + ".",
            "Use 3–16 characters: Latin letters, digits and _.");
        c.access.wrongNameCase = kickCard("Check the nickname", "You are joining as " + v("{name}") + ".",
            "Your account is " + v("{correct_name}") + ", join with exactly this nickname.");

        String admin = "Account management";
        c.admin.usage = usage(use, cmd("/auth", "<info|ip|alerts|figures|unlink|unlock|freeze|unfreeze|backup|unregister|changepassword|forcelogin|forceregister|forcepremium|broadcast|migrate>", "/auth ", admin, l));
        c.admin.commands.unregister = usage(use, cmd("/auth unregister", "<player>", "/auth unregister ", "Delete a player account", l));
        c.admin.commands.changepassword = usage(use, cmd("/auth changepassword", "<player> <password>", "/auth changepassword ", "Set a new password", l));
        c.admin.commands.forcelogin = usage(use, cmd("/auth forcelogin", "<player>", "/auth forcelogin ", "Authenticate a player", l));
        c.admin.commands.forceregister = usage(use, cmd("/auth forceregister", "<player> <password>", "/auth forceregister ", "Register a player", l));
        c.admin.commands.forcepremium = usage(use, cmd("/auth forcepremium", "<player>", "/auth forcepremium ", "Toggle premium login", l));
        c.admin.commands.migrate = usage(use, cmd("/auth migrate", "<TIAUTH|AUTHME|MCAUTH|LIMBOAUTH|NLOGIN> <JDBC URL> [user] [password]", "/auth migrate ", "Import accounts from another plugin", l));
        c.admin.commands.broadcast = usage(use, cmd("/auth broadcast", "<message>", "/auth broadcast ", "Announce to all players", l));
        c.admin.unregister.success = ok("Account " + c(NAME, "{player}") + c(TEXT, " was deleted."));
        c.admin.changepassword.success = ok("Password for " + c(NAME, "{player}") + c(TEXT, " was changed."));
        c.admin.forcelogin.success = ok("Player " + c(NAME, "{player}") + c(TEXT, " was force-authenticated."));
        c.admin.forceregister.success = ok("Account " + c(NAME, "{player}") + c(TEXT, " was registered."));
        c.admin.forcepremium.success = ok("Premium mode for " + c(NAME, "{player}") + c(TEXT, " was changed."));
        c.admin.migrate.success = ok("Imported accounts" + arrow() + v("<bold>{count}</bold>"));
        c.admin.migrate.error = err("Database migration failed.");
        c.admin.broadcast.success = ok("Announcement sent to all players.");
        c.admin.commands.info = usage(use, cmd("/auth info", "<player>", "/auth info ", "Everything about a player account", l));
        c.admin.commands.ip = usage(use, cmd("/auth ip", "<IP | player>", "/auth ip ", "Accounts from one IP", l));
        c.admin.commands.backup = usage(use, cmd("/auth backup", "[list | restore <file>]", "/auth backup ", "Database backups", l));
        c.admin.commands.limbo = usage(use, cmd("/auth limbo", "[restart]", "/auth limbo", "Embedded server", l));
        c.admin.limbo.status = info("Embedded server " + v("{type}") + arrow() + c(SOFT_DIM, "{address} · {state}"));
        c.admin.limbo.off = info("The embedded server is disabled.");
        c.admin.limbo.restarting = ok("Restarting the embedded server.");
        c.admin.files.header = info("Settings files" + arrow() + c(SOFT_DIM, "{folder}"));
        c.admin.files.texts = info("Texts for players:");
        c.admin.files.line = c(TEXT, " " + "{file}") + arrow() + c(SOFT_DIM, "{description}");
        c.admin.files.missing = warn("{file}" + arrow() + c(SOFT_DIM, "{description} · missing, will be created on reload"));
        c.admin.commands.unlock = usage(use, cmd("/auth unlock", "<player | IP>", "/auth unlock ", "Lift rejoin delay, login lockout and IP ban", l));
        c.admin.info.header = "\n  " + heading("{player}") + "  {state}";
        c.admin.info.stateAuthenticated = c(OK, "● in game, logged in");
        c.admin.info.stateWaiting = c(WARN, "● in game, not logged in");
        c.admin.info.stateOffline = c(SOFT_DIM, "○ offline");
        c.admin.info.uuid = row("UUID", copy("{uuid}", VALUE, "UUID", l));
        c.admin.info.registered = row("Registered", v("{registered_at}") + c(SOFT_DIM, " · IP ") + inline("/pnauth ip {registered_ip}", "{registered_ip}", "All accounts from this IP", press("LMB", "Show")));
        c.admin.info.lastLogin = row("Last login", v("{last_login}") + c(SOFT_DIM, " · IP ") + inline("/pnauth ip {last_ip}", "{last_ip}", "All accounts from this IP", press("LMB", "Show")));
        c.admin.info.protection = row("Protection", c(SOFT, "2FA ") + v("{totp}") + c(SOFT_DIM, " · ") + c(SOFT, "premium ") + v("{premium}"));
        c.admin.info.links = row("Linked", v("{links}"));
        c.admin.info.sameIp = row("Same IP", v("{count}") + " " + c(SOFT_DIM, "accounts") + "  "
                + inline("/pnauth ip {last_ip}", "show", "All accounts from this IP", press("LMB", "Show")));
        c.admin.info.blocks = row("Blocked", c(WARN, "{blocks}") + "  "
                + inline("/pnauth unlock {player}", "lift", "Lift all blocks", press("LMB", "Run")));
        c.admin.info.actions = "  " + suggestLink("/pnauth changepassword {player} ", "New password", "Set a new password", press("LMB", "Insert into chat"))
                + "   " + inline("/pnauth forcelogin {player}", "Log in", "Let the player in without a password", press("LMB", "Run"))
                + "   " + suggestLink("/pnauth forcepremium {player}", "Premium", "Toggle premium login", press("LMB", "Insert into chat"))
                + "   " + suggestLink("/pnauth unregister {player}", "Delete", "Delete the account. A backup can bring it back.", press("LMB", "Insert into chat"));
        c.admin.info.yes = "yes";
        c.admin.info.no = "no";
        c.admin.info.on = "on";
        c.admin.info.off = "off";
        c.admin.info.never = "never";
        c.admin.info.none = "none";
        c.admin.ip.header = "\n  " + heading("IP {ip}") + "  " + c(SOFT_DIM, "accounts: {count}");
        c.admin.ip.entry = "  " + c(ACCENT, "▸") + " " + inline("/pnauth info {player}", "{player}", "Account details", press("LMB", "Show"))
                + "  " + c(SOFT_DIM, "{how} · {last_login}");
        c.admin.ip.registeredHere = "registered";
        c.admin.ip.loggedHere = "login";
        c.admin.ip.both = "registered and login";
        c.admin.ip.empty = warn("No accounts from " + v("{ip}") + c(TEXT, "."));
        c.admin.alts.registered = warn(v("{player}") + c(TEXT, " registered from IP ")
                + inline("/pnauth ip {ip}", "{ip}", "All accounts from this IP", press("LMB", "Show"))
                + c(SOFT_DIM, " · {count} acc.") + arrow() + v("{accounts}"));
        c.admin.alts.blocked = warn(v("{player}") + c(TEXT, " was not let in: registration limit on IP ")
                + inline("/pnauth ip {ip}", "{ip}", "All accounts from this IP", press("LMB", "Show")) + arrow() + v("{accounts}"));
        c.admin.alts.on = ok("Multi-account alerts" + arrow() + c(OK, "<bold>on</bold>"));
        c.admin.alts.off = info("Multi-account alerts" + arrow() + c(SOFT_DIM, "<bold>off</bold>"));
        c.admin.commands.unlink = usage(use, cmd("/auth unlink", "<player> [messenger | all]", "/auth unlink ", "Show or unlink messengers", l));
        c.admin.unlink.nothing = info(v("{player}") + c(TEXT, " has nothing linked."));
        c.admin.unlink.entry = info(v("{player}") + c(SOFT, "  {service}") + arrow() + v("{account}") + c(SOFT_DIM, "  /auth unlink {player} {id}"));
        c.admin.unlink.done = ok(c(TEXT, "{service} unlinked from ") + v("{player}"));
        c.admin.unlock.done = ok(v("{target}") + c(TEXT, " unblocked") + arrow() + c(SOFT_DIM, "{blocks}"));
        c.admin.unlock.nothing = info(v("{target}") + c(TEXT, " has no blocks."));
        c.admin.freeze.frozen = ok(v("{target}") + c(TEXT, " is frozen: nobody can log in."));
        c.admin.freeze.unfrozen = ok(v("{target}") + c(TEXT, " is unfrozen."));
        c.admin.freeze.notFrozen = info(v("{target}") + c(TEXT, " was not frozen."));
        c.admin.freeze.usage = info(c(TEXT, "/pnauth freeze|unfreeze <player>"));
        c.admin.unlock.rejoin = "rejoin {duration}";
        c.admin.unlock.lockout = "login {duration}";
        c.admin.unlock.captcha = "captcha";
        c.admin.unlock.captchaEntry = warn(v("{player}") + c(SOFT_DIM, " {ip}") + c(TEXT, " captcha block, {seconds} s"));
        c.admin.unlock.ban = "IP {duration}";
        c.admin.backup.created = ok("Backup created" + arrow() + v("{file}") + c(SOFT_DIM, " · {accounts} acc. · {size}"));
        c.admin.backup.header = "\n  " + heading("Backups") + "  " + c(SOFT_DIM, "{folder} · total {count}");
        c.admin.backup.entry = "  " + c(ACCENT, "▸") + " " + suggestLink("/pnauth backup restore {file}", "{file}", "Bring back deleted accounts from this backup. Existing ones are not changed.", press("LMB", "Insert into chat"))
                + "  " + c(SOFT_DIM, "{date} · {size}");
        c.admin.backup.empty = warn("No backups yet." + arrow() + inline("/pnauth backup", "Create now", "Back up the database", press("LMB", "Run")));
        c.admin.backup.restored = ok("Restored accounts" + arrow() + v("{accounts}") + c(SOFT_DIM, " · already present {skipped} · bot data {data}"));
        c.admin.backup.notFound = err("Backup not found" + arrow() + inline("/pnauth backup list", "list backups", "Show all backups", press("LMB", "Show")));
        c.admin.backup.error = err("Backup failed, see the console.");
        c.admin.backup.disabled = err("Backups are unavailable on this platform.");
        c.adminHelp = List.of(
                helpHeader("Admin commands", "click to insert"),
                helpLine("/pnauth info", "<player>", "account details", "/pnauth info ", l),
                helpLine("/pnauth ip", "<IP | player>", "accounts from one IP", "/pnauth ip ", l),
                helpLine("/pnauth unlink", "", "unlink a messenger of a player", "/pnauth unlink ", l),
                helpLine("/pnauth figures", "", "all login figures", "/pnauth figures", l),
                helpLine("/pnauth alerts", "", "multi-account alerts on/off", "/pnauth alerts", l),
                helpLine("/pnauth unlock", "<player | IP>", "lift blocks", "/pnauth unlock ", l),
                helpLine("/pnauth freeze", "<player>", "close the login to an account", "/pnauth freeze ", l),
                helpLine("/pnauth unfreeze", "<player>", "open it again", "/pnauth unfreeze ", l),
                helpLine("/pnauth limbo", "[restart]", "embedded server", "/pnauth limbo", l),
                helpLine("/pnauth config", "", "settings files", "/pnauth config", l),
                helpLine("/pnauth changepassword", "<player> <password>", "new password", "/pnauth changepassword ", l),
                helpLine("/pnauth forcelogin", "<player>", "log in without password", "/pnauth forcelogin ", l),
                helpLine("/pnauth forceregister", "<player> <password>", "register", "/pnauth forceregister ", l),
                helpLine("/pnauth forcepremium", "<player>", "premium login", "/pnauth forcepremium ", l),
                helpLine("/pnauth unregister", "<player>", "delete account", "/pnauth unregister ", l),
                helpLine("/pnauth backup", "[list | restore]", "backups", "/pnauth backup ", l),
                helpLine("/pnauth migrate", "<plugin> <JDBC URL>", "import from another plugin", "/pnauth migrate ", l),
                helpLine("/pnauth broadcast", "<text>", "announce to all", "/pnauth broadcast ", l),
                helpLine("/pnauth reload", "", "reload settings", "/pnauth reload", l));

        c.logout.disconnect = screen(BRAND_FROM, BRAND_TO, "You have logged out", "See you soon!", "Reconnect whenever you want to play again");
        c.unregister.disconnect = screen(WARN, WARN_TO, "Account deleted", "Your account data has been removed.", "You can register again on your next join");

        c.totp.secret = info(c(SOFT, "2FA secret") + arrow() + copy("{secret}", VALUE, "2FA secret", l));
        c.totp.uri = info(c(SOFT, "App link") + arrow() + copy("{uri}", COMMAND, "Authenticator link", l));
        c.totp.recovery = info(c(SOFT, "Recovery codes") + arrow() + copy("{codes}", TEXT, "Keep them somewhere safe", l));
        c.totp.confirm = info("Confirm setup" + arrow() + cmd("/totp verify", "<code>", "/totp verify ", "Confirm two-factor code", l));

        c.dialog.register.title = heading("Registration");
        c.dialog.register.description = c(SOFT, "Create a strong password to protect your account.");
        c.dialog.register.password = c(SOFT, "Password");
        c.dialog.register.repeat = c(SOFT, "Repeat password");
        c.dialog.register.button = heading("Register");
        c.dialog.login.title = heading("Login");
        c.dialog.login.description = c(SOFT, "Enter your password to continue.");
        c.dialog.login.password = c(SOFT, "Password");
        c.dialog.login.button = heading("Log in");
        c.dialog.error = err("{error}") + c(SOFT_DIM, "  window closed  ")
                + "<auth:open_dialog><hover:show_text:'" + hoverCard(COMMAND, "Login window", "Bring it back", press("LMB", "Open"))
                + "'>" + c(COMMAND, "<underlined>Open again</underlined>") + "</hover></auth>";

        c.reminder.login = info("Log in to keep playing" + arrow() + cmd("/login", "<password>", "/login ", "Sign in to your account", l));
        c.reminder.register = info("Register to start playing" + arrow() + cmd("/register", "<password> <repeat>", "/register ", "Create an account", l));
        c.kick.timeout = kickCard("Time is up", "You did not authenticate in time.", "Reconnect and try again");
        c.kick.locked = kickCard("Too many attempts", "The password was entered wrong too many times.", "Join again in " + v("{duration}") + ".");
        c.kick.frozen = kickCard("Account frozen", "The account was frozen in " + v("{service}") + ".", "Unfreeze it in the bot.");
        c.kick.denied = kickCard("Login denied", "The login was denied in " + v("{service}") + ".",
            "If it was not you, change your password.");
        c.kick.expired = kickCard("Not confirmed", "The login was not confirmed in " + v("{service}") + " in time.", "Join again and press the button sooner.");

        c.display.title = heading("Authentication");
        c.display.subtitle = c(SOFT, "Sign in to enter the server");
        c.display.actionbar = grad(BRAND_FROM, BRAND_TO, "Authenticate to continue");
        c.display.bossbar = c(TEXT, "{action}") + c(SOFT_DIM, " » ") + c(VALUE, "{seconds} sec");
        c.display.bossbarRegister = "Registration";
        c.display.bossbarLogin = "Authentication";

        c.captcha.questionSequence = cardText("", " " + heading("SECURITY CHECK"), " " + c(TEXT, "What number comes next?"), "");
        c.captcha.questionCode = cardText("", " " + heading("SECURITY CHECK"), " " + c(TEXT, "Rewrite the digits"), "");
        c.captcha.question = cardText("", " " + heading("SECURITY CHECK"), " " + c(TEXT, "Solve the example"), "");
        c.captcha.mapCode = cardText("", " " + heading("SECURITY CHECK"), " " + c(TEXT, "Rewrite the code from the map in your hand"), "");
        c.captcha.mapMath = cardText("", " " + heading("SECURITY CHECK"), " " + c(TEXT, "Solve the example on the map in your hand"), "");
        c.captcha.hintType = " " + c(ACCENT, "➜") + " " + c(TEXT, "Just type the answer in chat") + "  " + c(SOFT_DIM, "or /captcha ANSWER");
        c.captcha.hintOther = " " + c(COMMAND, "<underlined>↻ Another one</underlined>");
        c.captcha.title = heading("Security check");
        c.captcha.blocked = cardText(heading("TOO MANY ATTEMPTS"), "", c(TEXT, "Try again in {time}"));
        c.captcha.attemptsLeft = warn("Attempts before a temporary block: {count}");
        c.captcha.subtitle = c(SOFT, "type the answer in chat");
        c.captcha.success = ok("Security check passed.");
        c.captcha.invalid = err("Wrong answer" + arrow() + c(SOFT, "here is a new one"));
        c.captcha.expired = err("The check expired" + arrow() + c(SOFT, "request a new one"));
        c.captcha.retry = c(COMMAND, "<underlined>↻ New check</underlined>");

        c.steps.welcomeNew = "<white>Welcome, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>";
        c.steps.welcomeBack = "<white>Welcome back, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>";
        c.steps.greeting = "<white>Hi, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>";
        c.steps.time = "Time left: {timeout_duration}";
        problem(c.steps.error.wrongPassword, "Wrong password", "check the layout and Caps Lock");
        problem(c.steps.error.locked, "Too many attempts", "wait and join again");
        problem(c.steps.error.passwordsMismatch, "Passwords differ", "create the password again");
        problem(c.steps.error.passwordFormat, "Wrong length", "use {min} to {max} characters");
        problem(c.steps.error.passwordName, "Your nickname is in it", "choose another one");
        problem(c.steps.error.passwordCommon, "Too simple", "try two words and digits");
        problem(c.steps.error.passwordLeaked, "This password has leaked", "choose another one");
        problem(c.steps.error.passwordOnlyDigits, "Digits only", "add a word");
        problem(c.steps.error.passwordNeedsDigits, "Not enough digits", "at least {digits}");
        problem(c.steps.error.passwordNeedsLetters, "Not enough letters", "at least {letters}");
        problem(c.steps.error.totpInvalid, "Wrong code", "take a fresh one from the app");
        c.steps.bar.text = "{steps}<color:#6B7682>   |   </color>{time}";
        c.steps.bar.parts.done = "<color:#86EFAC>✔ {step}</color>";
        c.steps.bar.parts.current = "<bold><color:#FFB347>{step}</color></bold>";
        c.steps.bar.parts.later = "<color:#6B7682>{step}</color>";
        c.steps.bar.parts.separator = "<color:#6B7682>  ›  </color>";
        c.steps.bar.parts.time = "<bold><color:#67E8F9>{time}</color></bold>";
        c.steps.bar.parts.timeHurry = "<bold><color:#FFB347>{time}</color></bold>";
        c.steps.bar.error = "<bold><color:#FF8A8A>✖ {error}</color></bold><color:#6B7682>   |   </color>{time}";
        c.steps.card.done = " <color:#86EFAC>●  {step}</color>";
        c.steps.card.current = " <color:#FFB347>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient></bold>";
        c.steps.card.failed = " <color:#FF8A8A>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient></bold>";
        c.steps.card.later = " <color:#6B7682>●  {step}</color>";
        c.steps.card.hint = "    <color:#AEB8C2>↳ <italic>{hint}</italic></color>";
        c.steps.card.error = "    <color:#FF8A8A>✖ {error}</color>";
        c.steps.card.advice = "    <color:#AEB8C2>↳ {advice}</color>";
        c.steps.card.result = " <color:#67E8F9>✦</color>  <gradient:#67E8F9:#A78BFA:#F9A8D4>{step}</gradient>";
        c.steps.card.resultHint = "    <color:#AEB8C2>↳ {hint}</color>";
        c.steps.card.time = " <color:#6B7682>{text}</color>";
        c.steps.card.timeHurry = " <color:#FFB347>{text}</color>";
        c.steps.screen.title = "<gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient>";
        c.steps.screen.subtitle = "<color:#AEB8C2>{hint}</color>";
        c.steps.screen.errorTitle = "<color:#FF8A8A>✖ {error}</color>";
        c.steps.screen.errorSubtitle = "<color:#AEB8C2>{advice}</color>";
        step(c.steps.register, "Create a password", "Password created", "Password", "type it <color:#FFE29A>in chat</color> · <color:#A7F3D0>{min}</color>+ characters", "<color:#FFE29A>/register</color> · <color:#A7F3D0>{min}</color>+ characters");
        step(c.steps.repeat, "Repeat the password", "Password repeated", "Repeat", "type <color:#FFE29A>the same one</color> again", "<color:#FFE29A>the same one</color> again");
        step(c.steps.login, "Enter your password", "Password accepted", "Password", "just type it <color:#FFE29A>in chat</color>", "<color:#FFE29A>/login</color> <password>");
        step(c.steps.totp, "Enter the 2FA code", "2FA passed", "2FA", "type the code <color:#FFE29A>in chat</color>", "<color:#FFE29A>/totp verify</color> <code>");
        step(c.steps.join, "Play", "You are in", "Play", "enjoy", "enjoy");
        c.prompt.howChatRegister = "<color:#FFB347>▶</color> <color:#FFFFFF>Just type the password in chat</color>";
        c.prompt.howChatLogin = "<color:#FFB347>▶</color> <color:#FFFFFF>Just type the password in chat</color>";
        c.prompt.howCommandRegister = "<click:suggest_command:'/register '><hover:show_text:'Click to insert'><color:#FFB347>▶</color> <color:#FFFFFF>Type</color> <color:#A7F3D0><underlined>/register</underlined></color></hover></click>";
        c.prompt.howCommandLogin = "<click:suggest_command:'/login '><hover:show_text:'Click to insert'><color:#FFB347>▶</color> <color:#FFFFFF>Type</color> <color:#A7F3D0><underlined>/login</underlined></color></hover></click>";
        c.prompt.repeatPassword = "<color:#FFB347>▶</color> <color:#FFFFFF>Type the same password again</color>";
        c.welcome.unauthenticated = cardText(" <color:#E8ECF2>Welcome back, <gradient:#FF5F6D:#FFC371:#47E891:#4FACFE:#B26BFF>{player}</gradient></color>",
                "",
                lbl("Type your password"),
                val("the one you registered with"),
                " <color:#69747E>Time left:</color> <color:#A7F3D0>{timeout_duration}</color>",
                "",
                " {how}");
        c.welcome.unregistered = cardText(" <color:#E8ECF2>Welcome, <gradient:#FF5F6D:#FFC371:#47E891:#4FACFE:#B26BFF>{player}</gradient></color>",
                "",
                lbl("Make up a password"),
                val("{min} to {max} characters"),
                " <color:#69747E>Time left:</color> <color:#A7F3D0>{timeout_duration}</color>",
                "",
                " {how}");
        c.session.restored = "<green>Signed in without a password: same address and client.</green>";
        c.session.clientChanged = "<yellow>Your client settings changed. Enter your password.</yellow>";
        c.session.clientTotp = "<yellow>Client recognised. Enter your 2FA code: /totp [code]</yellow>";
        c.auth.registered = cardText(title(OK, "Account created, {player}"),
                "",
                lbl("Password"),
                " " + c(SOFT_DIM, "↳ ") + passwordHover("hover to see", "Your password", "Do not show it on stream"),
                "",
                "",
                action("LMB", "Insert into chat", "/changepassword ", "Change password", "Type the old and the new password"));
        c.auth.wrongPassword = cardText(title(ERROR, "Wrong password"),
                "",
                lbl("Check"),
                val("layout and Caps Lock"),
                "",
                "",
                action("LMB", "Insert into chat", "/login ", "Try again", "Type your password"));
        c.auth.passwordsMismatch = cardText(title(ERROR, "Passwords differ"),
                "",
                lbl("What to do"),
                val("type the same password twice"),
                "",
                "",
                action("LMB", "Insert into chat", "/register ", "Type again", "Type the password twice"));
        c.auth.passwordFormat = cardText(title(WARN, "Wrong password length"),
                "",
                lbl("Needed"),
                val("{min} to {max} characters"),
                "",
                "",
                action("LMB", "Insert into chat", "/register ", "Type again", "Type the password twice"));
        c.auth.passwordName = cardText(title(WARN, "Name in the password"),
                "",
                lbl("Why not"),
                val("every player sees the name"),
                lbl("Tip"),
                val("two words and digits"),
                action("LMB", "Insert into chat", "/register ", "Type again", "Choose another password"));
        c.auth.passwordCommon = cardText(title(WARN, "Password is too simple"),
                "",
                lbl("Why not"),
                val("such passwords are guessed first"),
                lbl("Tip"),
                val("two words and digits"),
                action("LMB", "Insert into chat", "/register ", "Type again", "Choose another password"));
        c.auth.passwordOnlyDigits = cardText(title(WARN, "Digits only"),
                "",
                lbl("Why not"),
                val("digit passwords are guessed fast"),
                lbl("Tip"),
                val("add a word"),
                action("LMB", "Insert into chat", "/register ", "Type again", "Choose another password"));
        c.auth.passwordNeedsDigits = cardText(title(WARN, "Add digits"),
                "",
                lbl("Digits needed"),
                val("at least {digits}"),
                lbl("Tip"),
                val("a word and a year"),
                action("LMB", "Insert into chat", "/register ", "Type again", "Choose another password"));
        c.auth.passwordNeedsLetters = cardText(title(WARN, "Add letters"),
                "",
                lbl("Letters needed"),
                val("at least {letters}"),
                lbl("Tip"),
                val("a word and digits"),
                action("LMB", "Insert into chat", "/register ", "Type again", "Choose another password"));
        c.auth.passwordLeakedLogin = cardText(title(WARN, "Your password has leaked"),
                "",
                lbl("Where"),
                val("in public breach lists"),
                lbl("What to do"),
                val("/changepassword old new"));
        c.auth.passwordLeaked = cardText(title(ERROR, "Password has leaked"),
                "",
                lbl("Where"),
                val("in public breach lists"),
                lbl("Tip"),
                val("change it on other sites too"),
                action("LMB", "Insert into chat", "/register ", "Type again", "Choose another password"));
        c.auth.locked = cardText(title(WARN, "Too many attempts"),
                "",
                lbl("Login is closed"),
                val("wait and join again"));
        c.reminder.urgent = cardText(title(WARN, "Hurry up"),
                "",
                lbl("Disconnecting soon"),
                val("enter the password to stay"));
        c.view.toCompact = " " + c(SOFT_DIM, "Does not fit?") + " " + link("Compact view", "Text only, no picture", press("LMB", "Switch"));
        c.view.toFull = link("Full view", "Card with the picture", press("LMB", "Switch"));
        c.link.code = cardText("", " <gradient:#67E8F9:#A78BFA><bold>{service}</bold></gradient>" + c(SOFT_DIM, "  " + "linking"), "",
                " " + c("#FFB347", "●") + "  " + "<bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>" + "Open the bot" + "</gradient></bold>",
                "    " + c(SOFT_DIM, "↳ ") + pill("open_url", "{url}", "#67E8F9", "Open the bot", "{hint}"),
                " " + c(SOFT_DIM, "●  " + "Send it the code"),
                "    " + c(SOFT_DIM, "↳ ") + pill("copy_to_clipboard", "{code}", "#A7F3D0", "{code}", "Click to copy"),
                " " + c(SOFT_DIM, "●  " + "Confirm here"),
                " " + c(SOFT_DIM, "The code is valid for {minutes} min"));
        c.link.confirm = cardText("", " <gradient:#67E8F9:#A78BFA><bold>{service}</bold></gradient>" + c(SOFT_DIM, "  " + "linking"), "",
                " " + c("#86EFAC", "●  " + "Code sent"),
                " " + c("#FFB347", "●") + "  " + "<bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>" + "Confirm the link" + "</gradient></bold>",
                "    " + c(SOFT_DIM, "↳ ") + c(VALUE, "{account}"),
                "    " + pill("run_command", "/link accept", "#86EFAC", "✔ " + "Link", "This is my messenger. Every login will ask me there") + "   " + pill("run_command", "/link deny", "#FF8A8A", "✖ " + "Reject", "Not me or a mistake. Nothing gets linked, the sender is told"), "",
                " " + c(SOFT_DIM, "Not your messenger? Press Reject"));
        c.link.done = cardText("", " <gradient:#67E8F9:#A78BFA><bold>{service}</bold></gradient>" + c(SOFT_DIM, "  " + "linking"), "",
                " " + c("#86EFAC", "●  " + "Code sent"),
                " " + c("#86EFAC", "●  " + "Link confirmed"),
                " " + c("#67E8F9", "✦") + "  <gradient:#67E8F9:#A78BFA:#F9A8D4>" + "Logins are confirmed in the bot" + "</gradient>",
                "    " + c(SOFT_DIM, "↳ ") + c(VALUE, "{account}"));
        c.link.statusLinked = "  " + c("#86EFAC", "●") + "  " + c(TEXT, "{service}") + "  " + c(VALUE, "{account}") + "   "
                + pill("run_command", "/link remove {id}", "#FF8A8A", "Unlink", "Logins will no longer be confirmed in the bot");
        c.link.statusLocked = "  " + c("#86EFAC", "●") + "  " + c(TEXT, "{service}") + "  " + c(VALUE, "{account}")
                + c(SOFT_DIM, "   " + "unlink in the bot");
        c.link.statusFree = "  " + c(SOFT_DIM, "●") + "  " + c(TEXT, "{service}") + "  " + c(SOFT_DIM, "not linked") + "   "
                + pill("run_command", "/link {id}", "#67E8F9", "Link", "Link {service} to the account");
        c.link.reminder = cardText("", "  " + c("#FFB347", "●") + "  " + grad("#FFB347", "#FF772A", "<bold>Your account is open</bold>"),
                "     " + c(SOFT_DIM, "↳ ") + c(SOFT, "confirm logins in your messenger"),
                "       " + pill("run_command", "/link", "#67E8F9", "✦ Protect", "Only you will be let in: every login asks you in the bot") + c(SOFT_DIM, "  takes a minute"), "");
        c.link.requiredServer = note("#FF8A8A", "#FF5C7A", "{server} is closed for you", "it needs a linked messenger") + "   "
                + pill("run_command", "/link", "#67E8F9", "Link", "Show the available messengers");
        c.link.unlinkInBot = note("#FFB347", "#FF772A", "Not from here", "{service} is unlinked only in the bot");
        c.link.unlinkByAdmin = note("#FFB347", "#FF772A", "Staff only", "ask the administration to unlink {service}");
        c.link.waiting = note("#67E8F9", "#A78BFA", "Confirm the login", "the button is already in {service}");
        c.link.disabled = note("#C2CBD3", "#8A8F98", "Linking is off", "this server does not use messengers");
        c.link.starting = note("#FFB347", "#FF772A", "{service} is waking up", "try again in a few seconds");
        c.link.noPending = note("#C2CBD3", "#8A8F98", "Nothing to confirm", "the request is closed or expired") + "   " + pill("run_command", "/link", "#67E8F9", "My links", "Show linked messengers");
        c.link.denied = note("#FF8A8A", "#FF5C7A", "Linking rejected", "nothing was linked, your account is safe");
        c.link.cancelled = note("#C2CBD3", "#8A8F98", "Linking cancelled", "cancelled in {service}");
        c.link.removed = note("#86EFAC", "#67E8F9", "{service} unlinked", "logins are no longer confirmed there");
        c.link.notLinked = note("#C2CBD3", "#8A8F98", "{service} is not linked", "there is nothing to remove");
        c.link.usage = usage(use, cmd("/link", "[{services} | remove <messenger>]", "/link ", "Link a messenger to the account", l));
        c.link.kicked = screen(WARN, WARN_TO, "You were disconnected", "This was done through the {service} bot.", "If it was not you, change the password");
        c.view.saved = ok("View saved.");
        c.auth.success = ok("You are logged in. " + c(NAME, "Welcome!"));
        c.broadcast.message = info(heading("Announcement") + arrow() + c(TEXT, "{message}"));

        c.title.login.success = grad(OK, OK_TO, "<bold>Welcome back</bold>");
        c.subtitle.login.success = c(SOFT, "Have a good game!");
        c.title.register.success = heading("Account created");
        c.subtitle.register.success = c(SOFT, "Welcome to the server!");
        c.title.error = grad(ERROR, ERROR_TO, "<bold>Login failed</bold>");
        c.subtitle.error = c(TEXT, "{error}");
        c.title.processingFrames = shimmer("Checking the password");
        c.subtitle.processing = c(SOFT, "Please wait a moment");
        c.title.processingCodeFrames = shimmer("Checking the 2FA code");
        c.subtitle.processingCode = c(SOFT, "Two-factor protection");

        c.config.reload.success = ok("Configuration reloaded.");
        c.config.reload.invalid = err("Configuration was not reloaded" + arrow() + c(SOFT, "{error}"));
        c.config.reload.failed = err("Could not apply configuration" + arrow() + c(SOFT, "{error}"));
        c.config.reload.restartRequired = warn("Section " + v("{section}") + c(TEXT, " needs a proxy restart."));
        return c;
    }
}
