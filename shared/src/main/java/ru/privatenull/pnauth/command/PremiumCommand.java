package ru.privatenull.pnauth.command;

import static ru.privatenull.pnauth.command.CommandSupport.completed;
import static ru.privatenull.pnauth.command.CommandSupport.normalize;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthUser;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.config.files.LoginMethodsFile;
import ru.privatenull.pnauth.message.Message;

/** {@code /premium}: игрок сам включает и выключает вход по лицензии. */
final class PremiumCommand {
    private static final Duration CONFIRM_TIME = Duration.ofMinutes(1);

    private final AuthApi api;
    private final Map<UUID, Long> confirming = new ConcurrentHashMap<>();
    /** Есть ли лицензия с таким ником. */
    Function<String, CompletableFuture<Boolean>> licensed = MojangProfiles::exists;

    PremiumCommand(AuthApi api) {
        this.api = api;
    }

    CompletionStage<List<String>> run(UUID player, List<String> args) {
        if (!api.isAuthenticated(player)) {
            return completed(Config.TEXTS.COMMANDS.RESULT.NOT_AUTHENTICATED.text());
        }
        AuthUser user = api.user(player).orElse(null);
        LoginMethodsFile.Premium settings = Config.METHODS.PREMIUM;
        if (user == null || !settings.ENABLED || !settings.SELF_SERVICE || !api.premiumSelfService()) {
            return reply(Config.TEXTS.PREMIUM.PREMIUM.UNAVAILABLE);
        }
        String action = args.isEmpty() ? "" : normalize(args.get(0));
        return switch (action) {
            case "off" -> disable(player, user);
            case "confirm" -> confirm(player, user, settings);
            case "" -> offer(player, user, settings);
            default -> reply(Config.TEXTS.PREMIUM.PREMIUM.USAGE);
        };
    }

    private CompletionStage<List<String>> offer(UUID player, AuthUser user, LoginMethodsFile.Premium settings) {
        if (user.premium()) {
            return reply(Config.TEXTS.PREMIUM.PREMIUM.ALREADY);
        }
        return allowed(player, user, settings).thenApply(refusal -> {
            if (refusal != null) {
                return List.of(refusal.text());
            }
            confirming.put(player, System.nanoTime() + CONFIRM_TIME.toNanos());
            return List.of(Config.TEXTS.PREMIUM.PREMIUM.WARNING.text(
                Map.of("minutes", Long.toString(Math.max(1, settings.FIRST_LOGIN_WITHIN.toMinutes())))));
        });
    }

    private CompletionStage<List<String>> confirm(UUID player, AuthUser user, LoginMethodsFile.Premium settings) {
        Long until = confirming.remove(player);
        if (user.premium() || until == null || System.nanoTime() - until > 0) {
            return reply(user.premium() ? Config.TEXTS.PREMIUM.PREMIUM.ALREADY : Config.TEXTS.PREMIUM.PREMIUM.NOTHING_TO_CONFIRM);
        }
        // Пока игрок думал, привязку могли снять, поэтому условия проверяются ещё раз.
        return allowed(player, user, settings).thenCompose(refusal -> {
            if (refusal != null) {
                return reply(refusal);
            }
            return api.togglePremium(player).thenCompose(result -> {
                if (result != AuthResult.SUCCESS) {
                    return reply(Config.TEXTS.COMMANDS.OPERATION_ERROR);
                }
                return api.startPremiumTrial(player, settings.FIRST_LOGIN_WITHIN).thenCompose(started -> started
                    ? reply(Config.TEXTS.PREMIUM.PREMIUM.ENABLED)
                    // Без пробы режим не оставляем: игрок с пиратским клиентом потерял бы аккаунт.
                    : api.togglePremium(player).thenCompose(ignored -> reply(Config.TEXTS.COMMANDS.OPERATION_ERROR)));
            });
        });
    }

    private CompletionStage<List<String>> disable(UUID player, AuthUser user) {
        if (!user.premium()) {
            return reply(Config.TEXTS.PREMIUM.PREMIUM.NOT_ENABLED);
        }
        return api.togglePremium(player).thenApply(result -> List.of((result == AuthResult.SUCCESS
            ? Config.TEXTS.PREMIUM.PREMIUM.DISABLED : Config.TEXTS.COMMANDS.OPERATION_ERROR).text()));
    }

    /** {@code null} — включать можно, иначе причина отказа. */
    private CompletableFuture<Message> allowed(UUID player, AuthUser user, LoginMethodsFile.Premium settings) {
        CompletableFuture<Boolean> linked = !settings.REQUIRE_LINK ? CompletableFuture.completedFuture(true)
            : api.verification() == null ? CompletableFuture.completedFuture(false)
            : api.verification().bindings(player).thenApply(bindings -> !bindings.isEmpty());
        return linked.thenCompose(ok -> !ok ? CompletableFuture.completedFuture(Config.TEXTS.PREMIUM.PREMIUM.NEED_LINK)
            : licensed.apply(user.username()).handle((found, error) -> error != null
                ? Config.TEXTS.PREMIUM.PREMIUM.CHECK_FAILED
                : found ? null : Config.TEXTS.PREMIUM.PREMIUM.NO_LICENSE));
    }

    private static CompletionStage<List<String>> reply(Message message) {
        return completed(message.text());
    }
}
