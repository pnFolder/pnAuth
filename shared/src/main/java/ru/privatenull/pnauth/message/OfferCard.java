package ru.privatenull.pnauth.message;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import ru.privatenull.pnauth.config.Config;

/** Карточка «Защитить аккаунт?» рядом с картинкой: способы подключения и «пропустить». */
final class OfferCard {
    private OfferCard() {
    }

    /**
     * @param methods id способа (telegram, discord, vk, totp или id другого бота) и его название
     * @param time    сколько ещё ждём решения, уже словами
     */
    static String build(LoginSteps steps, AuthMessages messages, UUID playerId, String player, Map<String, String> methods, String time) {
        var texts = Config.TEXTS.LOGIN.STEPS.OFFER;
        List<String> buttons = new ArrayList<>();
        methods.forEach((id, name) -> buttons.add(messages.text(switch (id) {
            case "telegram" -> texts.TELEGRAM;
            case "discord" -> texts.DISCORD;
            case "vk" -> texts.VK;
            case "totp" -> texts.TOTP;
            default -> texts.OTHER;
        }, Map.of("id", id, "name", name))));
        String body = "\n" + messages.text(texts.TITLE, Map.of("player", player))
            + "\n" + messages.text(texts.HINT, Map.of())
            + "\n\n    " + String.join("   ", buttons)
            + "\n\n    " + messages.text(texts.SKIP, Map.of())
            + "\n" + messages.text(texts.LEFT, Map.of("time", time));
        return steps.framed(playerId, GhastCard.Mood.IDLE, body);
    }
}
