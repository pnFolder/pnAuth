package ru.privatenull.pnauth.message;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.api.AuthStatus;

import java.util.Map;
import java.util.UUID;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginStepsTest {
    private final UUID player = UUID.randomUUID();

    private static AuthMessages messages() {
        AuthMessages messages = AuthMessages.load("ru", MessageFormat.MINI_MESSAGE);
        messages.cardValues(Map.of("timeout", "60", "min", "8", "max", "64"));
        messages.passwordInChat(true);
        return messages;
    }

    private static void classic(AuthMessages messages) {
        messages.formats(messages.formats().withStepsStyle(messages.formats().steps().withBarStyle("classic")));
    }

    @Test
    void compactBarShowsTheTaskWithATimerAndRotatesHints() {
        AuthMessages messages = messages();
        messages.welcome(AuthStatus.UNREGISTERED, "Steve", player);

        String first = plain(messages.steps().bar(AuthStatus.UNREGISTERED, "Steve", player, "01:30"));
        assertTrue(first.contains("Придумайте пароль") && first.contains("[90 сек.]"), first);
        String second = plain(messages.steps().bar(AuthStatus.UNREGISTERED, "Steve", player, "01:27"));
        assertTrue(second.contains("Напишите в чат") && second.contains("[87 сек.]"), second);
        String third = plain(messages.steps().bar(AuthStatus.UNREGISTERED, "Steve", player, "01:24"));
        assertTrue(third.contains("Или /register"), third);
        String again = plain(messages.steps().bar(AuthStatus.UNREGISTERED, "Steve", player, "01:21"));
        assertTrue(again.contains("Придумайте пароль"), again);
        assertTrue(messages.steps().barPreview().size() > 1);
        // На экране крупно одно слово, чтобы не обрезалось.
        String[] screen = messages.steps().title(AuthStatus.UNREGISTERED, "Steve", player);
        assertTrue(plain(screen[0]).equals("Пароль"), screen[0]);
    }

    @Test
    void registrationGoesFromPasswordToRepeat() {
        AuthMessages messages = messages();
        String first = messages.welcome(AuthStatus.UNREGISTERED, "Steve", player);
        assertTrue(first.contains("Steve") && plain(first).contains("от 8 символов") && first.contains("●"), first);

        assertTrue(first.contains("█"), "рядом гаст: " + first);
        // Ровно десять строк: столько видно в закрытом чате.
        assertTrue(first.split("\n", -1).length == 10, first);

        messages.steps().repeating(player, true);
        String second = messages.steps().chat(AuthStatus.UNREGISTERED, "Steve", player);
        assertTrue(second.contains("Придумайте пароль") && plain(second).contains("напишите тот же"), second);
        assertFalse(plain(second).contains("от 8 символов"), second);
        classic(messages);
        assertTrue(messages.steps().bar(AuthStatus.UNREGISTERED, "Steve", player, "00:40").contains("✔ Пароль") && !messages.steps().bar(AuthStatus.UNREGISTERED, "Steve", player, "00:40").contains("❶"));
    }

    @Test
    void cardAfterTheCaptchaStillHasTheGhast() {
        AuthMessages messages = messages();
        messages.steps().captcha(AuthStatus.UNREGISTERED, "Steve", player, null);
        messages.steps().captchaSolved(player);
        String card = messages.welcome(AuthStatus.UNREGISTERED, "Steve", player);
        assertTrue(card.contains("█") && plain(card).contains("Пройдите проверку"), card);
    }

    @Test
    void screenIsQuietDuringCaptchaAndWithoutColumn() {
        AuthMessages messages = messages();
        classic(messages);
        assertNull(messages.steps().title(AuthStatus.UNAUTHENTICATED, "Steve", player));
        messages.welcome(AuthStatus.UNAUTHENTICATED, "Steve", player);
        assertTrue(messages.steps().title(AuthStatus.UNAUTHENTICATED, "Steve", player)[0].contains("Введите пароль"));
        messages.steps().pause(player, true);
        assertNull(messages.steps().title(AuthStatus.UNAUTHENTICATED, "Steve", player));
    }

    @Test
    void successShowsEveryStepPassedOnce() {
        AuthMessages messages = messages();
        assertNull(messages.steps().done("secret1", "Steve", player));
        messages.welcome(AuthStatus.UNREGISTERED, "Steve", player);
        String done = messages.steps().done("secret1", "Steve", player);
        assertTrue(done.contains("Аккаунт создан") && done.contains("Вы в игре") && done.contains("●●"), done);
        assertTrue(done.contains("secret1") && done.contains("changepassword") && done.contains("9EFC65"), done);
        assertTrue(done.split("\n", -1).length == 10, done);
        assertNull(messages.steps().done("secret1", "Steve", player));
    }

    @Test
    void errorStaysInsideTheColumn() {
        AuthMessages messages = messages();
        assertNull(messages.steps().error(LoginProblem.WRONG_PASSWORD, AuthStatus.UNAUTHENTICATED, "Steve", player, Map.of()));
        messages.welcome(AuthStatus.UNREGISTERED, "Steve", player);
        for (LoginProblem problem : LoginProblem.values()) {
            String card = messages.steps().error(problem, AuthStatus.UNREGISTERED, "Steve", player,
                Map.of("min", "8", "max", "64", "digits", "1", "letters", "1"));
            assertTrue(card.contains("FF5E7E") && !card.contains("steps.error"), card);
            assertTrue(card.split("\n", -1).length == 10, card);
        }
    }

    @Test
    void compactViewKeepsTheSameSpacingWithoutGhast() {
        AuthMessages messages = messages();
        String full = messages.welcome(AuthStatus.UNREGISTERED, "Steve", player);
        messages.views().toggle(player);
        String compact = messages.steps().chat(AuthStatus.UNREGISTERED, "Steve", player);
        assertFalse(compact.contains("█"), compact);
        String[] lines = compact.split("\n", -1);
        assertTrue(lines.length == full.split("\n", -1).length, compact);
        assertTrue(lines[0].isEmpty() && lines[2].isEmpty(), compact);
    }

    @Test
    void everyFigureFitsTheCard() {
        for (Figures.Figure figure : Figures.all()) {
            assertTrue(figure.shape().size() == 10, figure.id());
            assertTrue(figure.shape().stream().allMatch(row -> row.matches("[Xe.]{9}")), figure.id());
            assertTrue(figure.shape().stream().anyMatch(row -> row.contains("e")), figure.id());
            assertTrue(messages().steps().figures(figure.id()).get(0).split("\n", -1).length == 10, figure.id());
        }
        assertTrue(Figures.all().stream().map(Figures.Figure::id).distinct().count() == Figures.all().size());
    }

    @Test
    void figureRuleDecidesWhatToShow() {
        LocalDate day = LocalDate.of(2026, 1, 10);
        assertTrue(Figures.pick("cat", "Steve", player, 1, day).id().equals("cat"));
        assertTrue(Figures.pick("нет такой", "Steve", player, 1, day).id().equals("ghast"));
        assertTrue(Figures.pick("player", "Steve", player, 1, day).equals(Figures.pick("player", "steve", UUID.randomUUID(), 2, day)));
        assertTrue("snowflake,tree,gift,penguin".contains(Figures.pick("season", "Steve", player, 5, day).id()));
        assertTrue(LongStream.range(0, 100)
            .mapToObj(login -> Figures.pick("random", "Steve", player, login, day).id()).distinct().count() > 15);
    }

    private static String plain(String card) {
        return card.replaceAll("<[^<>]*>", "");
    }

    @Test
    void gapPushesTheOldCardAway() {
        AuthMessages messages = messages();
        messages.formats(messages.formats().withChatGap(10));
        String card = messages.welcome(AuthStatus.UNREGISTERED, "Steve", player);
        assertTrue(card.startsWith("\n".repeat(10)) && card.split("\n", -1).length == 20, card);
    }

    @Test
    void cardReturnsSoonAfterAnError() throws InterruptedException {
        AuthMessages messages = messages();
        messages.formats(messages.formats().withStepsStyle(
            StepsStyle.DEFAULT.withTiming(Duration.ofSeconds(60), Duration.ofMillis(400))));
        messages.welcome(AuthStatus.UNREGISTERED, "Steve", player);
        assertFalse(messages.steps().resendDue(player));
        messages.steps().error(LoginProblem.PASSWORDS_MISMATCH, AuthStatus.UNREGISTERED, "Steve", player, Map.of());
        Thread.sleep(200);
        assertTrue(messages.steps().resendDue(player));
        messages.steps().chat(AuthStatus.UNREGISTERED, "Steve", player);
        assertFalse(messages.steps().resendDue(player));
    }

    @Test
    void errorShowsOnBarAndScreenThenGoesAway() {
        AuthMessages messages = messages();
        classic(messages);
        messages.welcome(AuthStatus.UNREGISTERED, "Steve", player);
        List<UUID> changed = new ArrayList<>();
        messages.steps().onChange(changed::add);
        messages.steps().error(LoginProblem.PASSWORD_LEAKED, AuthStatus.UNREGISTERED, "Steve", player, Map.of());
        assertTrue(messages.steps().title(AuthStatus.UNREGISTERED, "Steve", player)[0].contains("уже утёк"));
        assertTrue(messages.steps().bar(AuthStatus.UNREGISTERED, "Steve", player, "02:00").contains("уже утёк"));
        messages.steps().chat(AuthStatus.UNREGISTERED, "Steve", player);
        assertFalse(messages.steps().bar(AuthStatus.UNREGISTERED, "Steve", player, "02:00").contains("уже утёк"));
        assertTrue(changed.size() == 2);
    }

    @Test
    void ownBarTextNeedsNothingElse() {
        Map<String, Object> values = new HashMap<>();
        values.put("steps.bar.text", "{player}: {step} ({clock}) {number}/{total}");
        values.put("steps.register.name", "Придумайте пароль");
        AuthMessages messages = AuthMessages.of(values, MessageFormat.MINI_MESSAGE);
        classic(messages);
        assertTrue(messages.steps().bar(AuthStatus.UNREGISTERED, "Steve", player, "02:59")
            .equals("Steve: Придумайте пароль (02:59) 1/3"));
    }

    @Test
    void canBeSwitchedOff() {
        AuthMessages messages = messages();
        messages.formats(messages.formats().withSteps(false));
        assertNull(messages.steps().chat(AuthStatus.UNREGISTERED, "Steve", player));
        assertFalse(messages.welcome(AuthStatus.UNREGISTERED, "Steve", player).contains("●"));
    }
}
