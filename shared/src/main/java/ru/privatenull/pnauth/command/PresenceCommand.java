package ru.privatenull.pnauth.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.config.texts.PresenceTexts;
import ru.privatenull.pnauth.flow.OnlinePresence;

/** /auth presence [ник] и /auth release <ник>: кто какой ник держит; снять отметку, если прокси не вернётся. */
final class PresenceCommand {
    private volatile OnlinePresence presence;

    void presence(OnlinePresence value) {
        this.presence = value;
    }

    CompletionStage<List<String>> run(String command, List<String> args) {
        PresenceTexts texts = Config.TEXTS.ADMIN.ADMIN.PRESENCE;
        OnlinePresence current = presence;
        if (current == null) {
            return CompletableFuture.completedFuture(List.of(texts.DISABLED.text()));
        }
        boolean release = "release".equals(command);
        if (release ? args.size() != 1 : args.size() > 1) {
            return CompletableFuture.completedFuture(List.of(texts.USAGE.text()));
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                return release ? release(current, texts, args.get(0)) : view(current, texts, args);
            } catch (RuntimeException unavailable) {
                return List.of(texts.UNAVAILABLE.text());
            }
        });
    }

    private static List<String> release(OnlinePresence presence, PresenceTexts texts, String nick) {
        return List.of(presence.forceRelease(nick)
            .map(holder -> texts.RELEASED.text(Map.of("target", nick, "holder", holder)))
            .orElseGet(() -> texts.NOT_HELD.text(Map.of("target", nick))));
    }

    private static List<String> view(OnlinePresence presence, PresenceTexts texts, List<String> args) {
        if (!args.isEmpty()) {
            String nick = args.get(0);
            return List.of(presence.holder(nick)
                .map(holder -> texts.HOLDER.text(Map.of("target", nick, "holder", holder)))
                .orElseGet(() -> texts.FREE.text(Map.of("target", nick))));
        }
        Map<String, Long> held = presence.heldPlayers();
        if (held.isEmpty()) {
            return List.of(texts.NONE_HERE.text());
        }
        List<String> lines = new ArrayList<>();
        lines.add(texts.MINE.text(Map.of("count", Integer.toString(held.size()),
            "lifetime", Long.toString(OnlinePresence.lifetimeMillis() / 1000))));
        held.forEach((nick, seconds) -> lines.add(texts.ROW.text(Map.of("target", nick, "seconds", Long.toString(seconds)))));
        return lines;
    }
}
