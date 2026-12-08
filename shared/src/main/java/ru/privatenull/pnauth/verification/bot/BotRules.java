package ru.privatenull.pnauth.verification.bot;

import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.config.files.MessengersFile;

import java.util.Locale;
import java.util.Map;

/** Настройки, которые у каждого бота свои: слова меню, свой антиспам, обязательная подписка на канал. */
final class BotRules {
    private BotRules() {
    }

    /** Слово из {@code menu-words} бота: открывает меню, как {@code /start}. */
    static boolean menuWord(String botId, String said) {
        MessengersFile.Bot bot = Config.MESSENGERS.bot(botId);
        return bot != null && bot.MENU_WORDS != null && bot.MENU_WORDS.stream()
            .anyMatch(word -> word != null && !word.isBlank() && word.trim().toLowerCase(Locale.ROOT).equals(said.toLowerCase(Locale.ROOT)));
    }

    /** Антиспам бота: свои {@code flood-actions} и {@code flood-window}, а если они не заданы — общий {@code flood}. */
    static MessengersFile.Flood flood(String botId) {
        MessengersFile.Flood common = Config.MESSENGERS.FLOOD;
        MessengersFile.Bot bot = Config.MESSENGERS.bot(botId);
        if (bot == null || bot.FLOOD_ACTIONS <= 0 || bot.FLOOD_WINDOW == null || bot.FLOOD_WINDOW.isZero()) {
            return common;
        }
        MessengersFile.Flood own = new MessengersFile.Flood();
        own.ACTIONS = bot.FLOOD_ACTIONS;
        own.WINDOW = bot.FLOOD_WINDOW;
        return own;
    }

    /**
     * Выполняет {@code action}, если подписка не нужна или есть. Нет подписки — просит подписаться.
     * Не вышло проверить (бот не админ канала, неверное имя) — пускает и пишет в лог: настройка не должна
     * закрывать привязку всем.
     */
    static void gate(ChatBot bot, String chat, Runnable action) {
        MessengersFile.Bot settings = Config.MESSENGERS.bot(bot.id());
        if (settings != null && !settings.LINKS_OPEN) {
            bot.reply(chat, bot.texts.linksClosed.joined(), Map.of()).exceptionally(bot::failed);
            return;
        }
        String channel = settings == null || settings.REQUIRE_CHANNEL == null ? "" : settings.REQUIRE_CHANNEL.trim();
        if (channel.isEmpty() || !(bot instanceof ChannelGate gate)) {
            action.run();
            return;
        }
        gate.subscribed(chat, channel).whenComplete((yes, error) -> {
            if (error != null) {
                bot.logger.warning(bot.displayName + ": не удалось проверить подписку на " + channel + ": "
                    + BotErrors.cause(error) + ". Бот должен быть администратором канала; привязку пока пускаю.");
                action.run();
            } else if (yes) {
                action.run();
            } else {
                bot.reply(chat, bot.texts.subscribeRequired.joined(), Map.of("channel", channel)).exceptionally(bot::failed);
            }
        });
    }
}
