package ru.privatenull.pnauth.service.preference;

import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.DialogPreference;
import ru.privatenull.pnauth.config.settings.DialogSettings;
import ru.privatenull.pnauth.event.DialogPreferenceChangedEvent;
import ru.privatenull.pnauth.service.core.AuthState;
import ru.privatenull.pnauth.service.core.Session;
import ru.privatenull.pnauth.storage.AuthRecord;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Выбор игрока между окнами-диалогами и командами чата. */
public class DialogPreferenceService {
    /** Режим HUB: выбор лежит в общих записях. */
    public static final String NAMESPACE = "pnauth";
    public static final String KEY = "dialog-preference";

    private final AuthState state;

    public DialogPreferenceService(AuthState state) {
        this.state = state;
    }

    private DialogSettings dialogs() {
        return state.features.dialogs();
    }

    public DialogPreference dialogPreference(UUID uniqueId) {
        Session session = state.sessions.get(uniqueId);
        return (session != null && session.record() != null) ? session.record().dialogPreference() : DialogPreference.AUTO;
    }

    public CompletableFuture<AuthResult> setDialogPreference(UUID uniqueId, DialogPreference preference) {
        return state.async(() -> {
            if (!dialogs().allowPlayerPreference()) {
                return AuthResult.DIALOG_PREFERENCE_DISABLED;
            }
            Session session = state.sessions.get(uniqueId);
            if (session == null) {
                return AuthResult.NOT_JOINED;
            }
            AuthRecord record = session.record();
            if (record == null) {
                return AuthResult.NOT_JOINED;
            }
            if (state.sharedStore != null) {
                state.sharedStore.putAddonData(NAMESPACE, record.uniqueId().toString(), KEY, preference.name(), null,
                    state.clock.millis());
            } else {
                state.repository.updateDialogPreference(uniqueId, preference);
            }
            AuthRecord updated = record.withDialogPreference(preference);
            state.replaceSession(uniqueId, session, session.with(updated));
            state.events.callEvent(new DialogPreferenceChangedEvent(uniqueId, updated.realName(), preference));
            return AuthResult.DIALOG_PREFERENCE_UPDATED;
        });
    }

    public boolean shouldUseDialog(UUID uniqueId, int clientProtocol, boolean platformSupportsDialogs) {
        if (!platformSupportsDialogs || !dialogs().enabled() || clientProtocol < dialogs().minClientProtocol()) {
            return false;
        }
        return dialogPreference(uniqueId) != DialogPreference.DISABLED;
    }

    public boolean shouldUseCommandFallback(UUID uniqueId, int clientProtocol, boolean platformSupportsDialogs) {
        return !shouldUseDialog(uniqueId, clientProtocol, platformSupportsDialogs) && dialogs().fallbackToCommands();
    }
}
