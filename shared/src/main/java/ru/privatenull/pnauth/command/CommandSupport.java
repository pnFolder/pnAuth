package ru.privatenull.pnauth.command;

import ru.privatenull.pnauth.message.Messages;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.platform.AuthEnvironment;

/** Общее для всех команд: ответы, тексты результатов и запись ошибок. */
final class CommandSupport {
    final AuthApi api;
    final AuthMessages messages;

    CommandSupport(AuthApi api, AuthMessages messages) {
        this.api = api;
        this.messages = messages;
    }

    static CompletionStage<List<String>> completed(String... messages) {
        return CompletableFuture.completedFuture(List.of(messages));
    }

    static CompletionStage<List<String>> completed(List<String> messages) {
        return CompletableFuture.completedFuture(messages);
    }

    static String normalize(String value) {
        String normalized = value != null ? value.trim().toLowerCase(Locale.ROOT) : "";
        return normalized.startsWith("/") ? normalized.substring(1) : normalized;
    }

    static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    String resultMessage(AuthResult result) {
        return messages.text(Messages.result(result));
    }

    void logFailure(String operation, Throwable error) {
        AuthEnvironment platform = api.platform();
        if (platform != null) {
            platform.getModule().getLogger()
                .with("component", "commands")
                .with("operation", operation)
                .error("Authentication command failed", error);
        }
    }
}
