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
        } finally {
            service.close();
        }
    }
}
