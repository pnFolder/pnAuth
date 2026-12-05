package ru.privatenull.pnauth.service.premium;

import ru.privatenull.pnauth.security.authority.CentralAccountAuthority;
import ru.privatenull.pnauth.api.AuthUser;
import java.util.concurrent.CompletableFuture;
import java.time.Duration;
import java.util.UUID;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.service.core.AuthState;

/** Самостоятельное включение лицензии для {@link AuthApi}. */
public interface PremiumSelfService extends AuthApi {
    AuthState premiumState();

    @Override
    default boolean premiumSelfService() {
        return premiumState().premiumVerifiable;
    }

    @Override
    default CompletableFuture<Boolean> startPremiumTrial(UUID player, Duration within) {
        AuthState state = premiumState();
        CentralAccountAuthority hub = state.centralAccountAuthority;
        if (hub != null) {
            // Срок считает Hub по своим часам. Имя берём из сессии: своей базы у прокси нет.
            String username = user(player).map(AuthUser::username).orElse("");
            return hub.premiumTrial(username, Math.max(1, within.toSeconds())).toCompletableFuture();
        }
        PremiumTrial.start(state.repository, player, within, state.clock.millis());
        return CompletableFuture.completedFuture(true);
    }
}
