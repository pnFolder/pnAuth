package ru.privatenull.pnauth.dialog

import ru.privatenull.pnauth.dialog.model.DialogLayout
import ru.privatenull.pnauth.dialog.model.DialogType

/** Complete platform-neutral description of a vanilla Minecraft dialog. */
@JvmRecord
data class PlayerDialog(val id: String, val layout: DialogLayout, val type: DialogType)
