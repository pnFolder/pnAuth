package ru.privatenull.pnauth.verification.bot;

import java.util.List;
import java.util.Map;

/** Сообщение о сбое защиты аккаунтов всем администраторам бота: owners, super-admins, admins и выданные в боте. */
final class BotAdminAlert {
    private BotAdminAlert() {
    }

    static void send(ChatBot bot, String kind, String detail) {
        String text = bot.fill(bot.texts.adminIncident.joined(), Map.of("kind", kind, "detail", detail));
        bot.admins().list().thenAccept(entries -> {
            for (BotAdmins.Entry entry : entries) {
                bot.send(entry.id(), text, List.of()).exceptionally(error -> {
                    bot.logger.warning(bot.displayName + ": администратору " + entry.id() + " не доставлено: " + ChatBot.cause(error));
                    return null;
                });
            }
        }).exceptionally(bot::failed);
    }
}
