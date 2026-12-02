package ru.privatenull.pnauth.event

import org.pnfolder.pnlibrary.api.events.bus.EventScope
import org.pnfolder.pnlibrary.api.plugin.PluginId
import org.pnfolder.pnlibrary.core.events.EventDispatcher

/** Isolated library scope for domain tests; production receives ModuleContext.events. */
fun authEvents(): EventScope {
    val owner = PluginId.of("pnauth-test")
    return EventDispatcher { _, _, _ -> }.scope(owner)
}
