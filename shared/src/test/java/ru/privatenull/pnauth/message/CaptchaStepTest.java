package ru.privatenull.pnauth.message;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.message.render.MessageComponents;

/** Капча — первый этап: в полосе сверху и в карточке, пока её не прошли. */
class CaptchaStepTest {
    private static String plain(AuthMessages messages, String text) {
        return PlainTextComponentSerializer.plainText().serialize(MessageComponents.deserialize(text, messages.format()));
    }

    @Test
    void captchaIsTheFirstStepOfTheBarAndTheCard() {
        AuthMessages messages = AuthMessages.load("ru", MessageFormat.MINI_MESSAGE);
        messages.formats(messages.formats().withStepsStyle(messages.formats().steps().withBarStyle("classic")));
        UUID player = UUID.randomUUID();
        messages.steps().captcha(AuthStatus.UNAUTHENTICATED, "Steve", player, Config.TEXTS.LOGIN.STEPS.CAPTCHA.TASK_MATH);

        String bar = plain(messages, messages.steps().bar(AuthStatus.UNAUTHENTICATED, "Steve", player, "02:40"));
        String card = plain(messages, messages.steps().captchaCard(player));
        assertTrue(bar.indexOf("● Проверка") >= 0 && bar.indexOf("○ Пароль") > bar.indexOf("● Проверка"), bar);
        assertTrue(card.contains("Пройдите проверку") && card.contains("Другое задание"), card);
        assertTrue(card.split("\n").length <= 20, card);

        messages.steps().captcha(AuthStatus.UNAUTHENTICATED, "Steve", player, null);
        String top = plain(messages, messages.steps().captchaFrame(player, Config.TEXTS.LOGIN.STEPS.CAPTCHA.TASK_EXAMPLE));
        String bottom = plain(messages, messages.steps().captchaCard(player));
        assertTrue(top.contains("решите пример") && bottom.contains("Другое задание"), top + bottom);

        messages.steps().captchaSolved(player);
        String after = plain(messages, messages.steps().bar(AuthStatus.UNAUTHENTICATED, "Steve", player, "02:30"));
        assertTrue(after.contains("✔ Проверка") && after.contains("● Пароль"), after);
    }
}
