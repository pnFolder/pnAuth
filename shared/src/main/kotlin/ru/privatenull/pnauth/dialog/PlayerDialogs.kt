package ru.privatenull.pnauth.dialog

import org.pnfolder.pnlibrary.api.audience.OnlinePlayer
import ru.privatenull.pnauth.dialog.model.DialogForm
import java.util.Optional
import java.util.UUID

/** Creates and manages dialogs independently from an authentication flow. */
interface PlayerDialogs {
    fun supported(player: OnlinePlayer): Boolean
    fun show(player: OnlinePlayer, dialog: PlayerDialog): DialogHandle

    /** Opens a high-level form whose button action identifiers are generated and routed internally. */
    fun show(player: OnlinePlayer, form: DialogForm): DialogHandle = form.show(this, player)

    fun find(playerId: UUID, dialogId: String): Optional<DialogHandle>
    fun close(playerId: UUID, dialogId: String): Boolean
    fun closeAll(playerId: UUID)
}
