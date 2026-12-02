package ru.privatenull.pnauth.event;

import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.plugin.PluginId;
import org.pnfolder.pnlibrary.core.events.EventDispatcher;

/** Isolated library scope for domain tests; production receives ModuleContext.events. */
public final class AuthEvents {
    private AuthEvents() {
    }

    public static EventScope authEvents() {
        PluginId owner = PluginId.of("pnauth-test");
        return new EventDispatcher((listener, event, error) -> {
        }).scope(owner);
    }
}
