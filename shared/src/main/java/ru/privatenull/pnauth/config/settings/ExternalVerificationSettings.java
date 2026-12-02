package ru.privatenull.pnauth.config.settings;

import ru.privatenull.pnauth.extension.AuthOperation;

import java.time.Duration;
import java.util.Set;

public record ExternalVerificationSettings(
    boolean enabled,
    Set<AuthOperation> operations,
    Duration lifetime,
    Callback callback,
    Discord discord,
    Telegram telegram,
    Vk vk,
    Custom custom
) {
    public record Callback(String host, int port, String publicUrl) {
    }

    public record Discord(boolean enabled, String webhookUrl) {
    }

    public record Telegram(boolean enabled, String botToken, String chatId) {
    }

    public record Vk(boolean enabled, String accessToken, String peerId, String apiVersion) {
    }

    public record Custom(boolean enabled, String url, String secret) {
    }

    public ExternalVerificationSettings {
        if (lifetime == null || lifetime.isZero() || lifetime.isNegative()) {
            throw new IllegalArgumentException("external-verification.lifetime-seconds must be positive");
        }
        if (callback == null || callback.port() < 1 || callback.port() > 65_535) {
            throw new IllegalArgumentException("external-verification.callback.port must be between 1 and 65535");
        }
        operations = operations == null ? Set.of() : Set.copyOf(operations);
        if (enabled) {
            if (operations.isEmpty()) {
                throw new IllegalArgumentException("external-verification.operations must not be empty");
            }
            if (callback.publicUrl() == null || !callback.publicUrl().startsWith("https://")) {
                throw new IllegalArgumentException("external-verification.callback.public-url must use HTTPS");
            }
            boolean anyProvider = (discord != null && discord.enabled())
                || (telegram != null && telegram.enabled())
                || (vk != null && vk.enabled())
                || (custom != null && custom.enabled());
            if (!anyProvider) {
                throw new IllegalArgumentException("external-verification requires at least one enabled provider");
            }
            if (discord != null && discord.enabled()
                && (discord.webhookUrl() == null || !discord.webhookUrl().startsWith("https://"))) {
                throw new IllegalArgumentException("Discord webhook URL must use HTTPS");
            }
            if (telegram != null && telegram.enabled()
                && (telegram.botToken() == null || telegram.botToken().isBlank()
                || telegram.chatId() == null || telegram.chatId().isBlank())) {
                throw new IllegalArgumentException("Telegram bot-token and chat-id are required");
            }
            if (vk != null && vk.enabled()
                && (vk.accessToken() == null || vk.accessToken().isBlank()
                || vk.peerId() == null || vk.peerId().isBlank())) {
                throw new IllegalArgumentException("VK access-token and peer-id are required");
            }
            if (custom != null && custom.enabled()) {
                if (custom.url() == null || !custom.url().startsWith("https://")) {
                    throw new IllegalArgumentException("Custom verification URL must use HTTPS");
                }
                if (custom.secret() == null || custom.secret().length() < 32) {
                    throw new IllegalArgumentException("Custom verification secret must contain at least 32 characters");
                }
            }
        }
    }
}
