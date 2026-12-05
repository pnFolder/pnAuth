package ru.privatenull.pnauth.verification.bot;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.config.files.MessengersFile;
import ru.privatenull.pnauth.event.BotInputEvent;

/** Считает сообщения и нажатия из каждого чата: лишние в пределах окна не обрабатываются. */
final class BotFlood {
    enum Verdict {
        /** Обработать. */
        ALLOW,
        /** Не обрабатывать и один раз сказать об этом. */
        WARN,
        /** Не обрабатывать молча. */
        DROP
    }

    private record Window(long start, int count) {
    }

    private final Map<String, Window> chats = new ConcurrentHashMap<>();

    /** Обрабатывать ли: не слишком ли часто и не забрал ли это себе аддон. */
    boolean accepts(ChatBot bot, BotInputEvent.Kind kind, String chat, String content) {
        Verdict verdict = check(chat, Config.MESSENGERS.FLOOD, System.currentTimeMillis());
        if (verdict == Verdict.WARN) {
            bot.reply(chat, bot.texts.tooOften.joined(), Map.of()).exceptionally(bot::failed);
        }
        if (verdict != Verdict.ALLOW) {
            return false;
        }
        BotInputEvent event = new BotInputEvent(bot.id(), kind, chat, content == null ? "" : content);
        bot.api.events().callEvent(event);
        return !event.cancelled();
    }

    Verdict check(String chat, MessengersFile.Flood rules, long now) {
        if (rules == null || !rules.ENABLED || rules.ACTIONS <= 0 || rules.WINDOW.isZero()) {
            return Verdict.ALLOW;
        }
        long length = rules.WINDOW.toMillis();
        if (chats.size() > 10_000) {
            chats.values().removeIf(window -> now - window.start() >= length);
        }
        Window current = chats.merge(chat, new Window(now, 1), (old, first) ->
            now - old.start() >= length ? first : new Window(old.start(), Math.min(old.count() + 1, rules.ACTIONS + 2)));
        if (current.count() <= rules.ACTIONS) {
            return Verdict.ALLOW;
        }
        return current.count() == rules.ACTIONS + 1 ? Verdict.WARN : Verdict.DROP;
    }
}
