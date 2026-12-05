package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.config.ConfigLayout;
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
    void textFileHasNoWrapperAndSettingsHaveNoTexts(@TempDir Path dir) throws Exception {
        Path config = dir.resolve("config.yml");
        Files.writeString(config, "locale: en\n");
        AuthConfig loaded = configuration(config).load();

        String totp = Files.readString(dir.resolve("login/2fa.yml"));
        assertTrue(totp.contains("messages:"), totp);
        assertTrue(totp.contains("totp-invalid:"), totp);
        String security = Files.readString(dir.resolve("protection/accounts.yml"));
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

        Path login = dir.resolve("login/screen.yml");
        String text = Files.readString(login);
        int start = text.indexOf("    saved:");
        int end = text.indexOf('\n', start);
        Files.writeString(login, text.substring(0, start) + "    saved: Сохранил, всё ок" + text.substring(end));

        AuthConfig reloaded = configuration.reload();
        AuthMessages edited = AuthMessagesYamlConfig.compose(reloaded.locale(), reloaded.texts(), MessageFormat.PLAIN);
        assertTrue(edited.text("view.saved").contains("Сохранил, всё ок"), edited.text("view.saved"));
    }

    @Test
    void ownScreenSpeedStaysAfterReload(@TempDir Path dir) throws Exception {
        PnAuthConfiguration configuration = configuration(dir.resolve("config.yml"));
        configuration.load();
        Path login = dir.resolve("login/screen.yml");
        Files.writeString(login, Files.readString(login).replaceFirst("(?m)^  screen:(\r?\n)", "  screen:$1    my-own:$1      speed: 7$1"));

        assertEquals(7, ((Number) configuration.reload().texts().get("screen.my-own.speed")).intValue());
    }

}
