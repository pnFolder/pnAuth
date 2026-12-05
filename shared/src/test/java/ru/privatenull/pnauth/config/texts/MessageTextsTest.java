package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.config.ConfigLayout;
import ru.privatenull.pnauth.config.legacy.LegacyConfigSplit;
import ru.privatenull.pnauth.config.legacy.LegacyMessagesSplit;
import ru.privatenull.pnauth.config.PnAuthConfiguration;
import ru.privatenull.pnauth.config.ConfigTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageFormat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessageTextsTest extends ConfigTestSupport {
    @Test
    void everyKeyHasTextFile() {
        Set<String> files = MessageLayout.FILES.stream().map(MessageLayout.TextFile::path).collect(Collectors.toSet());
        Set<String> used = new HashSet<>();
        for (String key : AuthMessagesYamlConfig.forLocale("ru").toFlatMap().keySet()) {
            String file = MessageLayout.fileOf(key);
            assertTrue(files.contains(file), key + " → " + file);
            used.add(file);
        }
        assertEquals(files, used, "в каждом файле текстов есть хоть один текст");
        assertEquals("texts/security.yml", MessageLayout.fileOf("access.ip_registered_limit_accounts"));
        assertEquals("texts/security.yml", MessageLayout.fileOf("result.invalid_password"));
        assertEquals("texts/2fa.yml", MessageLayout.fileOf("result.totp_invalid"));
        assertEquals("texts/login.yml", MessageLayout.fileOf("welcome.unregistered"));
        assertEquals("texts/admin.yml", MessageLayout.fileOf("admin.alts.registered"));
    }

    @Test
    void textFileHasNoWrapperAndSettingsHaveNoTexts(@TempDir Path dir) throws Exception {
        Path config = dir.resolve("config.yml");
        Files.writeString(config, "locale: en\n");
        AuthConfig loaded = configuration(config).load();

        String totp = Files.readString(dir.resolve("texts/2fa.yml"));
        assertFalse(totp.contains("texts:"), totp);
        assertTrue(totp.contains("totp-invalid:"), totp);
        String security = Files.readString(dir.resolve("texts/security.yml"));
        assertTrue(security.contains("ip-registered-limit:"), security);
        assertFalse(security.contains("access.ip-"), "вложенные разделы, без ключей с точками");
        for (ConfigLayout.File file : ConfigLayout.FILES) {
            Path path = dir.resolve(file.path());
            if (Files.isRegularFile(path)) {
                assertFalse(Files.readString(path).contains("\ntexts:"), file.path());
            }
        }
        AuthMessages messages = AuthMessagesYamlConfig.compose(loaded.locale(), loaded.texts(), MessageFormat.PLAIN);
        String english = messages.text("access.ip_registered_limit");
        assertTrue(english.contains("account") || english.contains("IP"), english);
    }

    @Test
    void reloadPicksUpEditedText(@TempDir Path dir) throws Exception {
        Path config = dir.resolve("config.yml");
        PnAuthConfiguration configuration = configuration(config);
        configuration.load();

        Path login = dir.resolve("texts/login.yml");
        String text = Files.readString(login);
        int start = text.indexOf("  saved:");
        int end = text.indexOf('\n', start);
        Files.writeString(login, text.substring(0, start) + "  saved: Сохранил, всё ок" + text.substring(end));

        AuthConfig reloaded = configuration.reload();
        AuthMessages edited = AuthMessagesYamlConfig.compose(reloaded.locale(), reloaded.texts(), MessageFormat.PLAIN);
        assertTrue(edited.text("view.saved").contains("Сохранил, всё ок"), edited.text("view.saved"));
    }

    @Test
    void textFilesHaveHeaderOnceAndRemovedKeyComesBack(@TempDir Path dir) throws Exception {
        Path config = dir.resolve("config.yml");
        PnAuthConfiguration configuration = configuration(config);
        configuration.load();

        for (MessageLayout.TextFile file : MessageLayout.FILES) {
            String text = Files.readString(dir.resolve(file.path()));
            assertTrue(text.startsWith(PnAuthConfiguration.textHeader(file)), file.path() + ":\n" + text);
        }

        Path login = dir.resolve("texts/login.yml");
        String text = Files.readString(login);
        int start = text.indexOf("  saved:");
        int end = text.indexOf('\n', start);
        Files.writeString(login, text.substring(0, start) + text.substring(end + 1));

        AuthConfig reloaded = configuration.reload();
        String after = Files.readString(login);
        assertTrue(after.contains("  saved:"), after);
        assertEquals(after.indexOf("# pnAuth: тексты"), after.lastIndexOf("# pnAuth: тексты"), after);
        assertTrue(after.startsWith("# pnAuth: тексты"), after);
        AuthMessages messages = AuthMessagesYamlConfig.compose(reloaded.locale(), reloaded.texts(), MessageFormat.PLAIN);
        assertFalse(messages.text("view.saved").isBlank());
    }

    @Test
    void ownScreenSpeedStaysAfterReload(@TempDir Path dir) throws Exception {
        PnAuthConfiguration configuration = configuration(dir.resolve("config.yml"));
        configuration.load();
        Path login = dir.resolve("texts/login.yml");
        Files.writeString(login, Files.readString(login).replaceFirst("(?m)^screen:(\r?\n)", "screen:$1  my-own:$1    speed: 7$1"));

        assertEquals(7, ((Number) configuration.reload().texts().get("screen.my-own.speed")).intValue());
    }

    @Test
    void oldMessagesFileMovesOnlyChangedTexts(@TempDir Path dir) throws Exception {
        Path config = dir.resolve("config.yml");
        Files.writeString(config, "locale: ru\n");
        Path messages = dir.resolve("messages");
        Files.createDirectories(messages);
        String unchanged = LegacyMessagesSplit.plain(
            AuthMessagesYamlConfig.forLocale("ru").toFlatMap().get(Config.TEXTS.TWO_FACTOR.RESULT.TOTP_INVALID.key()));
        Files.writeString(messages.resolve("messages_ru.yml"), """
            access:
              ip-online-limit: Слишком много игроков с вашего адреса
            result:
              totp-invalid: '%s'
            no-permission: Нет прав, друг
            unknown-old-key: что-то
            """.formatted(unchanged.replace("'", "''")));
        Files.writeString(messages.resolve("messages_en.yml"), "no-permission: nope\n");

        AuthConfig loaded = configuration(config).load();

        assertFalse(Files.exists(messages));
        Path moved = dir.resolve("old-config/messages/messages_ru.yml" + LegacyMessagesSplit.BACKUP_SUFFIX);
        assertTrue(Files.exists(moved));
        AuthMessages composed = AuthMessagesYamlConfig.compose("ru", loaded.texts(), MessageFormat.PLAIN);
        assertTrue(composed.text("access.ip_online_limit").contains("Слишком много игроков с вашего адреса"));
        assertTrue(composed.text("no-permission").contains("Нет прав, друг"));
        assertTrue(Files.readString(dir.resolve("texts/security.yml")).contains("Слишком много игроков с вашего адреса"));
        assertTrue(Files.readString(dir.resolve("texts/commands.yml")).contains("Нет прав, друг"));
        assertTrue(Files.readString(dir.resolve("texts/security.yml")).contains("ip-registered-limit:"),
            "остальные тексты файла дописывает pnLibrary");
        assertFalse(Files.readString(config).contains("texts:"));
        assertEquals(Map.of("access.ip-online-limit", "Слишком много игроков с вашего адреса", "no-permission", "Нет прав, друг"),
            LegacyMessagesSplit.changed(LegacyConfigSplit.read(moved), "ru"));
    }
}
