package ru.privatenull.pnauth.command;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthUser;
import ru.privatenull.pnauth.config.Config;

class PremiumCommandTest {
    private final List<String> calls = new ArrayList<>();
    private boolean premium;
    private boolean trialWorks = true;

    private PremiumCommand command(boolean licensed) {
        UUID id = UUID.randomUUID();
        AuthApi api = (AuthApi) Proxy.newProxyInstance(AuthApi.class.getClassLoader(), new Class<?>[]{AuthApi.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "isAuthenticated", "premiumSelfService" -> true;
                case "user" -> java.util.Optional.of(user(id));
                case "togglePremium" -> {
                    premium = !premium;
                    calls.add("toggle");
                    yield CompletableFuture.completedFuture(AuthResult.SUCCESS);
                }
                case "startPremiumTrial" -> {
                    calls.add("trial");
                    yield CompletableFuture.completedFuture(trialWorks);
                }
                default -> null;
            });
        PremiumCommand command = new PremiumCommand(api);
        command.licensed = name -> CompletableFuture.completedFuture(licensed);
        return command;
    }

    private AuthUser user(UUID id) {
        return new AuthUser(id, "Steve", java.time.Instant.EPOCH, java.time.Instant.EPOCH, premium, false, "10.0.0.1", ru.privatenull.pnauth.api.DialogPreference.AUTO);
    }

    private static List<String> run(PremiumCommand command, String... args) {
        return command.run(UUID.nameUUIDFromBytes(new byte[0]), List.of(args)).toCompletableFuture().join();
    }

    @Test
    void enablesOnlyAfterConfirmationAndCanBeTurnedOff() {
        PremiumCommand command = command(true);
        assertEquals(List.of(Config.TEXTS.PREMIUM.PREMIUM.NOTHING_TO_CONFIRM.text()), run(command, "confirm"));
        run(command);
        assertEquals(List.of(), calls);
        assertEquals(List.of(Config.TEXTS.PREMIUM.PREMIUM.ENABLED.text()), run(command, "confirm"));
        assertEquals(List.of("toggle", "trial"), calls);
        assertEquals(List.of(Config.TEXTS.PREMIUM.PREMIUM.DISABLED.text()), run(command, "off"));
    }

    @Test
    void turnsItselfBackOffWhenTheTrialCannotBeSet() {
        PremiumCommand command = command(true);
        trialWorks = false;
        run(command);
        assertEquals(List.of(Config.TEXTS.COMMANDS.OPERATION_ERROR.text()), run(command, "confirm"));
        assertEquals(List.of("toggle", "trial", "toggle"), calls);
        assertEquals(false, premium);
    }

    @Test
    void refusesNameWithoutLicence() {
        PremiumCommand command = command(false);
        assertEquals(List.of(Config.TEXTS.PREMIUM.PREMIUM.NO_LICENSE.text()), run(command));
        run(command, "confirm");
        assertEquals(List.of(), calls);
    }
}
