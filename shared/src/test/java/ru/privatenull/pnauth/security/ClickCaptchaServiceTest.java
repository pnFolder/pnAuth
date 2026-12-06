package ru.privatenull.pnauth.security;

import ru.privatenull.pnauth.config.files.LoginMethodsFile;
import java.util.List;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClickCaptchaServiceTest {
    @Test
    void mapCanShowASequenceAndTheAnswerIsTheNextNumber() {
        LoginMethodsFile.Captcha settings = new LoginMethodsFile.Captcha();
        settings.ENABLED = true;
        settings.MAP.TASKS = List.of("sequence");
        ClickCaptchaService captcha = new ClickCaptchaService(settings);
        UUID player = UUID.randomUUID();
        for (int i = 0; i < 50; i++) {
            ClickCaptchaService.Challenge challenge = captcha.issueImage(player);
            assertEquals("map_sequence", challenge.type());
            assertEquals(128 * 128, challenge.image().length);
            assertEquals(ClickCaptchaService.Result.SUCCESS, captcha.answer(player, challenge.answer()));
            captcha.clear(player);
        }
    }

    @Test
    void mapCanAskForTheLargestNumberOrACodeBackwards() {
        LoginMethodsFile.Captcha settings = new LoginMethodsFile.Captcha();
        settings.ENABLED = true;
        settings.MAP.TASKS = List.of("largest", "smallest", "reverse", "digit_sum", "double");
        ClickCaptchaService captcha = new ClickCaptchaService(settings);
        UUID player = UUID.randomUUID();
        for (int i = 0; i < 50; i++) {
            ClickCaptchaService.Challenge challenge = captcha.issueImage(player);
            assertEquals(128 * 128, challenge.image().length);
            assertEquals(ClickCaptchaService.Result.SUCCESS, captcha.answer(player, challenge.answer()));
            captcha.clear(player);
        }
    }

    @Test
    void acceptsOnlyThePlayerBoundOneTimeAnswer() {
        ClickCaptchaService captcha = new ClickCaptchaService(
            chatCaptcha()
        );
        UUID player = UUID.randomUUID();
        ClickCaptchaService.Challenge challenge = captcha.issue(player);
        assertFalse(captcha.verified(player));
        assertEquals(
            ClickCaptchaService.Result.EXPIRED,
            captcha.answer(UUID.randomUUID(), challenge.answer())
        );
        assertEquals(ClickCaptchaService.Result.SUCCESS, captcha.answer(player, challenge.answer()));
        assertTrue(captcha.verified(player));
        assertEquals(ClickCaptchaService.Result.EXPIRED, captcha.answer(player, challenge.answer()));
    }

    @Test
    void wrongAnswerBurnsTheChallenge() {
        ClickCaptchaService captcha = new ClickCaptchaService(
            chatCaptcha()
        );
        UUID player = UUID.randomUUID();
        String correct = captcha.issue(player).answer();

        assertEquals(ClickCaptchaService.Result.INVALID, captcha.answer(player, "x"));
        assertEquals(ClickCaptchaService.Result.EXPIRED, captcha.answer(player, correct));
        assertFalse(captcha.verified(player));
    }

    @Test
    void acceptsConcurrentCorrectAnswerOnlyOnce() throws Exception {
        ClickCaptchaService captcha = new ClickCaptchaService(
            chatCaptcha()
        );
        UUID player = UUID.randomUUID();
        String correct = captcha.issue(player).answer();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Callable<ClickCaptchaService.Result> attempt = () -> captcha.answer(player, correct);
            Future<ClickCaptchaService.Result> first = executor.submit(attempt);
            Future<ClickCaptchaService.Result> second = executor.submit(attempt);

            int successes = (first.get() == ClickCaptchaService.Result.SUCCESS ? 1 : 0)
                + (second.get() == ClickCaptchaService.Result.SUCCESS ? 1 : 0);
            assertEquals(1, successes);
            assertTrue(captcha.verified(player));
        } finally {
            executor.shutdownNow();
        }
    }

    private static LoginMethodsFile.Captcha chatCaptcha() {
        LoginMethodsFile.Captcha captcha = new LoginMethodsFile.Captcha();
        captcha.ENABLED = true;
        captcha.ANSWER_TIME = Duration.ofSeconds(30);
        captcha.MODES = List.of("chat");
        return captcha;
    }
}
