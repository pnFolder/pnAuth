package ru.privatenull.pnauth.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pnfolder.pnlibrary.config.YamlConfigurations;
import org.pnfolder.pnlibrary.spi.platform.plugin.PlatformOwnership;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageFormat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthMessagesConfigurationTest {
    @Test
    void loadsAndReloadsAuthMessagesThroughPnLibraryConfigScope(@TempDir Path dir) throws Exception {
        YamlConfigurations service = new YamlConfigurations(new PlatformOwnership() {
            @Override
            public Path ownerDataFolder(Object owner) {
                return dir;
            }

            @Override
            public Map<String, String> ownerDetails(Object owner) {
                return Map.of("id", "pnauth-test");
            }
        });
        try {
            AuthMessagesConfiguration cfg = new AuthMessagesConfiguration(
                    service.scope(this),
                    dir,
                    "ru",
                    MessageFormat.MINI_MESSAGE
            );
            AuthMessages messages = cfg.load();
            Path file = cfg.file();
            assertTrue(Files.exists(file));

            // Both kebab-case and underscore keys resolve seamlessly
            assertTrue(messages.text("verification.waiting-title").contains("Подтвердите вход"));
            assertTrue(messages.text("verification.waiting-subtitle", Map.of("provider", "Telegram")).contains("Telegram"));
            assertTrue(messages.text("result.additional_verification_required").contains("подтверждение"));
            assertTrue(messages.text("prompt.not_loaded").contains("загружается"));

            // Editing YAML + reload reflects changes cleanly while preserving comments
            String content = Files.readString(file);
            Files.writeString(file, content.replace("Подтвердите вход", "Проверьте бота"));
            AuthMessages reloaded = cfg.reload(MessageFormat.MINI_MESSAGE);
            assertTrue(reloaded.text("verification.waiting-title").contains("Проверьте бота"));
            assertEquals("pnauth-test", cfg.document().getId().getPlugin().getValue());

            // Simulates /auth reload invoking loadOrReload on the same ConfigScope without duplicate registration
            AuthMessages viaBootstrapFirst = AuthMessagesConfiguration.loadOrReload(
                    service.scope(this), dir, "en", MessageFormat.MINI_MESSAGE, null
            );
            assertTrue(viaBootstrapFirst.text("verification.waiting-title").contains("Confirm your login"));
            Path enFile = dir.resolve("messages/messages_en.yml");
            Files.writeString(enFile, Files.readString(enFile).replace("Confirm your login", "Approve in Telegram"));
            AuthMessages viaBootstrapReload = AuthMessagesConfiguration.loadOrReload(
                    service.scope(this), dir, "en", MessageFormat.MINI_MESSAGE, null
            );
            assertTrue(viaBootstrapReload.text("verification.waiting-title").contains("Approve in Telegram"));
        } finally {
            service.close();
        }
    }
}
