package ru.privatenull.pnauth.service.session;

import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.service.core.AuthState;
import ru.privatenull.pnauth.service.core.Session;
import ru.privatenull.pnauth.storage.AuthRecord;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Запоминает клиент вошедшего игрока. Пока игрок на сервере, запись обновляется:
 * сменил дальность прорисовки в игре — в следующий раз пароль не спросят.
 */
final class ClientMemory {
    private static final String NAMESPACE = "pnauth";
    private static final String KEY = "client-fingerprint";
    private static final int REFRESH_SECONDS = 20;

    private final AuthState state;

    ClientMemory(AuthState state) {
        this.state = state;
    }

    Map<String, String> saved(AuthRecord record) {
        return ClientTraits.decode(state.shared()
            .findAddonData(NAMESPACE, record.uniqueId().toString(), KEY, state.clock.millis()).orElse(""));
    }

    void forget(AuthRecord record) {
        state.shared().deleteAddonData(NAMESPACE, record.uniqueId().toString(), KEY);
    }

    void track(UUID uniqueId) {
        Session session = state.sessions.get(uniqueId);
        if (session != null && state.features.sessionRules().clientCheck().enabled() && state.clientInfo != null) {
            later(uniqueId, session.generation(), "", 1);
        }
    }

    private void later(UUID uniqueId, long generation, String written, int delay) {
        CompletableFuture.delayedExecutor(delay, TimeUnit.SECONDS).execute(() -> {
            Session session = state.sessions.get(uniqueId);
            if (state.closed.get() || session == null || session.generation() != generation
                || session.status() != AuthStatus.AUTHENTICATED || session.record() == null) {
                return;
            }
            String last = written;
            try {
                Map<String, String> current = state.clientInfo.apply(uniqueId);
                if (current != null) {
                    String text = ClientTraits.encode(current);
                    if (!text.equals(written)) {
                        state.shared().putAddonData(NAMESPACE, session.record().uniqueId().toString(), KEY,
                            text, null, state.clock.millis());
                        last = text;
                    }
                }
            } catch (RuntimeException error) {
                System.getLogger("pnAuth").log(System.Logger.Level.WARNING, "Не удалось запомнить клиент игрока", error);
            }
            later(uniqueId, generation, last, REFRESH_SECONDS);
        });
    }
}
