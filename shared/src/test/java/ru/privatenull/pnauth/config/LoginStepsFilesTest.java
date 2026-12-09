package ru.privatenull.pnauth.config;

import ru.privatenull.pnauth.config.texts.AuthMessagesYamlConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageFormat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Тексты этапов проходят через настоящие файлы, а настройка их включает. */
class LoginStepsFilesTest extends ConfigTestSupport {
    @Test
    void textsComeFromFiles(@TempDir Path dir) throws Exception {
        AuthConfig loaded = configuration(dir.resolve("config.yml")).load();
        assertTrue(Files.readString(dir.resolve("login/screen.yml")).contains("repeat-every: 8s"));
        String file = Files.readString(dir.resolve("login/screen.yml"));
        assertTrue(file.contains("steps:") && file.contains("short:") && file.contains("time-hurry:"), file);

        AuthMessages messages = AuthMessagesYamlConfig.compose("ru", loaded.texts(), MessageFormat.MINI_MESSAGE);
        messages.formats(loaded.formats());
        assertTrue(file.contains("style: compact") && file.contains("rotate-every: 3s"), file);
        messages.formats(messages.formats().withStepsStyle(messages.formats().steps().withBarStyle("classic")));
        UUID player = UUID.randomUUID();
        String column = messages.steps().chat(AuthStatus.UNREGISTERED, "Steve", player);
        assertTrue(column.contains("Придумайте пароль") && column.contains("Steve"), column);
        String bar = messages.steps().bar(AuthStatus.UNREGISTERED, "Steve", player, "01:00");
        assertTrue(file.contains("# steps.bar.text") && file.contains("parts:"), file);
        assertTrue(bar.contains("Пароль") && bar.contains("Повтор") && bar.contains("Игра") && bar.contains("01:00"), bar);
    }
}
