package ru.privatenull.pnauth.platform

import org.pnfolder.pnlibrary.api.audience.Audiences
import org.pnfolder.pnlibrary.api.network.NetworkProxy
import ru.privatenull.pnauth.dialog.PlayerDialogs
import ru.privatenull.pnauth.display.PlayerDisplay
import java.util.UUID

/** Dependencies for auth dialogs; players, network and scheduling come directly from pnLibrary. */
class AuthEnvironment(
    val audiences: Audiences,
    val module: org.pnfolder.pnlibrary.api.plugin.ModuleContext,
    val dialogs: PlayerDialogs,
    val display: PlayerDisplay,
    val proxy: NetworkProxy?,
    val serverName: String,
    val taskTarget: (UUID) -> Any? = { null },
) {
    val tasks get() = module.tasks
    val events get() = module.events
}
