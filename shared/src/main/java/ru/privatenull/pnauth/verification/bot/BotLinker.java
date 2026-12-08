package ru.privatenull.pnauth.verification.bot;

import ru.privatenull.pnauth.verification.DefaultVerificationService;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Привязка мессенджера администратором без кода: то же, что даёт {@code /link accept}, только без игрока. */
public final class BotLinker {
    private BotLinker() {
    }

    /** {@code false}, если бот работает не здесь (в Hub) и привязать отсюда нельзя. Прежний чат игрока заменяется. */
    public static CompletableFuture<Boolean> link(GameLink link, UUID playerId, String chat, String account) {
        if (!(link instanceof ChatBot bot)) {
            return CompletableFuture.completedFuture(false);
        }
        String player = bot.name(playerId);
        Map<String, String> meta = new LinkedHashMap<>();
        meta.put(ChatBot.ACCOUNT, account);
        meta.put(DefaultVerificationService.CONFIRM_LOGIN, "true");
        return bot.binding(playerId).thenCompose(previous -> {
            CompletableFuture<?> cleanup = previous.isPresent() && !previous.get().target().equals(chat)
                ? bot.chats.delete(previous.get().target(), playerId.toString())
                : CompletableFuture.completedFuture(null);
            return cleanup
                .thenCompose(ignored -> bot.verification.bind(playerId, bot.id(), chat, meta))
                .thenCompose(ignored -> bot.chats.put(chat, playerId.toString(), player))
                .thenApply(ignored -> {
                    // Чат узнаёт, что аккаунт привязан; недоставленное сообщение привязку не отменяет.
                    bot.reply(chat, bot.texts.linked.joined(), Map.of("player", player)).exceptionally(error -> null);
                    return true;
                });
        });
    }
}
