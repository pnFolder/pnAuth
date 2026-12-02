package ru.privatenull.pnauth.paper.listener;

import ru.privatenull.pnauth.paper.PnAuthPaperPlugin;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;

/** Releases pnAuth's pnLibrary registration before the shared runtime shuts down or is unloaded by hand. */
public class PnLibraryLifecycleListener implements Listener {
    private final PnAuthPaperPlugin plugin;

    public PnLibraryLifecycleListener(PnAuthPaperPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPluginDisable(PluginDisableEvent event) {
        if (!event.getPlugin().getName().equalsIgnoreCase("pnLibrary")) {
            return;
        }
        plugin.closePnLibrary();
    }
}
