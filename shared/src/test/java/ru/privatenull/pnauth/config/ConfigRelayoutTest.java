package ru.privatenull.pnauth.config;

import ru.privatenull.pnauth.config.texts.AuthMessagesYamlConfig;
import ru.privatenull.pnauth.config.legacy.ConfigRelayout;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageFormat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigRelayoutTest extends ConfigTestSupport {
    private static void write(Path dir, String file, String text) throws Exception {
        Path path = dir.resolve(file);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text);
    }

    /** Папка, как её оставила раскладка до 2026-12. */
    private static void devLayout(Path dir) throws Exception {
        write(dir, "config.yml", """
            _config-version: 2
            config-version: 14
            locale: ru
            access:
              block-chat: false
            texts:
              welcome:
                unregistered:
                  - '[message] Привет, {player}'
            """);
        write(dir, "security/password.yml", """
            _config-version: 1
            min-length: 12
            check-leaked: false
            texts:
              result:
                invalid-password: Не тот пароль, X
            """);
        write(dir, "security/login.yml", "max-attempts: 7\nlockout-seconds: 45\n");
        write(dir, "methods/totp.yml", "lockout-seconds: 90\n");
        write(dir, "methods/session.yml", "timeout-seconds: 75\nreminder-seconds: 0\n");
        write(dir, "commands.yml", """
            password-in-chat: false
            login:
              aliases: [l, log]
              cooldown-millis: 1500
            shortcuts:
              vk: link vk
            """);
        write(dir, "network/proxy.yml", """
            proxy: socks5://1.2.3.4:1080
            services:
              telegram: 'true'
              vk: 'false'
            connect-timeout-seconds: 15
            """);
        write(dir, "messengers/telegram.yml", """
            enabled: true
            token: t
            link-code-minutes: 7
            texts:
              welcome: Привет из бота
            buttons:
              approve: Да, я
            """);
        write(dir, "system/formats.yml", "duration-style: CLOCK\n");
        write(dir, "system/admin.yml", """
            texts:
              admin-help:
                - старая помощь
              admin:
                limbo:
                  'off': Лимбо выключен, X
            """);
    }

    @Test
    void devLayoutMoves(@TempDir Path dir) throws Exception {
        devLayout(dir);
        AuthConfig loaded = configuration(dir.resolve("config.yml")).load();

        String security = Files.readString(dir.resolve("security.yml"));
        assertTrue(security.contains("min-length: 12"), security);
        assertTrue(security.contains("check-on-register: false"), security);
        assertTrue(security.contains("lockout: 45s"), security);
        assertTrue(Files.readString(dir.resolve("login-methods.yml")).contains("lockout: 1m30s"));
        String commands = Files.readString(dir.resolve("commands.yml"));
        assertTrue(commands.contains("cooldown: 1s500ms") && commands.contains("log"), commands);
        assertFalse(commands.contains("cooldown-millis"), commands);
        assertTrue(commands.contains("vk: link vk"), commands);
        String main = Files.readString(dir.resolve("config.yml"));
        assertTrue(main.contains("password-in-chat: false") && main.contains("timeout: 1m15s"), main);
        assertTrue(main.startsWith("# pnAuth: главные настройки."), main);
        assertEquals(main.indexOf("# pnAuth: главные настройки."), main.lastIndexOf("# pnAuth: главные настройки."), main);
        assertTrue(main.contains("1h30m.\n\n#") || main.contains("1h30m.\r\n\r\n#"), "пустая строка после шапки:\n" + main);
        int login = main.indexOf("\nlogin:");
        int ui = main.indexOf("\ninterface:");
        int logs = main.indexOf("\nlogs:");
        assertTrue(main.indexOf("locale:") < login && login < ui && ui < logs,
            "порядок ключей как в новом config.yml:\n" + main);
        assertFalse(main.contains("config-version") || main.contains("texts:") || main.contains("access:"), main);
        assertTrue(Files.readString(dir.resolve("texts/security.yml")).contains("Не тот пароль, X"));
        String admin = Files.readString(dir.resolve("texts/admin.yml"));
        assertTrue(admin.contains("Лимбо выключен, X"), admin);
        assertFalse(admin.contains("старая помощь"), "список админ-команд берётся новый");
        assertTrue(Files.readString(dir.resolve("texts/login.yml")).contains("Привет, {player}"));
        String network = Files.readString(dir.resolve("network.yml"));
        assertTrue(network.contains("address: socks5://1.2.3.4:1080") && network.contains("telegram: true"), network);
        assertFalse(network.contains("'true'"), network);

        assertEquals(12, loaded.security().PASSWORD.MIN_LENGTH);
        assertEquals(7, loaded.security().ATTEMPTS.MAX);
        assertEquals(90, loaded.files().methods.TOTP.LOCKOUT.toSeconds());
        assertEquals(75, loaded.files().main.LOGIN.TIMEOUT.toSeconds());
        assertTrue(loaded.files().main.LOGIN.REMIND_EVERY.isZero());
        assertFalse(loaded.files().main.BEFORE_LOGIN.BLOCK_CHAT);
        assertFalse(loaded.files().main.LOGIN.PASSWORD_IN_CHAT);
        AuthMessages messages = AuthMessagesYamlConfig.compose("ru", loaded.texts(), MessageFormat.PLAIN);
        assertTrue(messages.text("result.invalid_password").contains("Не тот пароль, X"));

        for (String gone : List.of("security", "methods", "network", "system", "messengers")) {
            assertFalse(Files.exists(dir.resolve(gone)), gone);
        }
        assertTrue(Files.isRegularFile(dir.resolve("old-config/security/password.yml")));
        assertTrue(Files.readString(dir.resolve("old-config/config.yml")).contains("config-version: 14"));
    }

    @Test
    void botsMove(@TempDir Path dir) throws Exception {
        devLayout(dir);
        AuthConfig loaded = configuration(dir.resolve("config.yml")).load();

        String messengers = Files.readString(dir.resolve("messengers.yml"));
        assertTrue(messengers.contains("code-lifetime: 7m"), messengers);
        assertFalse(messengers.contains("Привет из бота") || messengers.contains("buttons:"), messengers);
        assertTrue(loaded.files().messengers.TELEGRAM.ENABLED);
        assertEquals("t", loaded.files().messengers.TELEGRAM.TOKEN);
        String texts = Files.readString(dir.resolve("texts/telegram.yml"));
        assertTrue(texts.contains("messages:") && texts.contains("Привет из бота"), texts);
        assertTrue(texts.contains("buttons:") && texts.contains("Да, я"), texts);
    }

    @Test
    void secondRunTouchesNothing(@TempDir Path dir) throws Exception {
        devLayout(dir);
        configuration(dir.resolve("config.yml")).load();
        List<String> before = snapshot(dir);
        try (Stream<Path> files = Files.walk(dir)) {
            List<String> leftovers = files
                .filter(path -> !dir.relativize(path).startsWith(ConfigRelayout.OLD_FOLDER))
                .map(path -> dir.relativize(path).toString())
                .filter(name -> name.contains(".before-sync-"))
                .toList();
            assertEquals(List.of(), leftovers, "после переноса в папке нет копий before-sync");
        }

        closeConfigurations();
        configuration(dir.resolve("config.yml")).load();

        assertEquals(before, snapshot(dir));
        assertFalse(ConfigRelayout.oldLayout(dir));
    }

    @Test
    void oldFileAlreadyInOldConfigGetsStamp(@TempDir Path dir) throws Exception {
        write(dir, "old-config/security/login.yml", "max-attempts: 1\n");
        write(dir, "security/login.yml", "max-attempts: 9\n");
        configuration(dir.resolve("config.yml")).load();

        assertEquals("max-attempts: 1\n", Files.readString(dir.resolve("old-config/security/login.yml")));
        try (Stream<Path> files = Files.list(dir.resolve("old-config/security"))) {
            assertEquals(2, files.count());
        }
    }

    private static List<String> snapshot(Path dir) throws Exception {
        List<String> result = new ArrayList<>();
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
                result.add(dir.relativize(file) + "\n" + Files.readString(file));
            }
        }
        return result;
    }
}
