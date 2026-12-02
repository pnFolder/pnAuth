package ru.privatenull.pnauth.service.preference

import ru.privatenull.pnauth.api.AuthResult
import ru.privatenull.pnauth.api.DialogPreference
import ru.privatenull.pnauth.event.DialogPreferenceChangedEvent
import ru.privatenull.pnauth.service.core.AuthState
import java.util.UUID
import java.util.concurrent.CompletableFuture

/** Выбор игрока между окнами-диалогами и командами чата. */
internal class DialogPreferenceService(private val state: AuthState) {
    private val dialogs get() = state.features.dialogs

    fun dialogPreference(uniqueId: UUID): DialogPreference = state.sessions[uniqueId]?.record?.dialogPreference ?: DialogPreference.AUTO

    fun setDialogPreference(uniqueId: UUID, preference: DialogPreference): CompletableFuture<AuthResult> = state.async {
        if (!dialogs.allowPlayerPreference) return@async AuthResult.DIALOG_PREFERENCE_DISABLED
        val session = state.sessions[uniqueId] ?: return@async AuthResult.NOT_JOINED
        val record = session.record ?: return@async AuthResult.NOT_JOINED
        state.repository.updateDialogPreference(uniqueId, preference)
        val updated = record.withDialogPreference(preference)
        state.replaceSession(uniqueId, session, session.with(updated))
        state.events.callEvent(DialogPreferenceChangedEvent(uniqueId, updated.realName, preference))
        AuthResult.DIALOG_PREFERENCE_UPDATED
    }

    fun shouldUseDialog(uniqueId: UUID, clientProtocol: Int, platformSupportsDialogs: Boolean): Boolean {
        if (!platformSupportsDialogs || !dialogs.enabled || clientProtocol < dialogs.minClientProtocol) return false
        return dialogPreference(uniqueId) != DialogPreference.DISABLED
    }

    fun shouldUseCommandFallback(uniqueId: UUID, clientProtocol: Int, platformSupportsDialogs: Boolean): Boolean =
        !shouldUseDialog(uniqueId, clientProtocol, platformSupportsDialogs) && dialogs.fallbackToCommands
}
