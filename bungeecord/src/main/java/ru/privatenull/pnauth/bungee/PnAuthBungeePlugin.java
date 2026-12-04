package ru.privatenull.pnauth.bungee;

import net.md_5.bungee.api.plugin.Plugin;
import org.pnfolder.pnlibrary.bungee.bootstrap.PnLibraryBootstrap;
import ru.privatenull.pnauth.api.PnAuthAccess;
import ru.privatenull.pnauth.config.settings.HttpSettings;
import ru.privatenull.pnauth.integration.PnLibraryRuntime;

import java.util.Map;
import java.util.logging.Level;

@SuppressWarnings("deprecation")
public class PnAuthBungeePlugin extends Plugin {
    static {
        HttpSettings.ensureProxyTunnelingAllowed();
    }

    private PnAuthBungeeRuntime runtime;
    private boolean pnLibraryReady;
    private PnLibraryRuntime pnLibrary;

    @Override
    public void onLoad() {
        try {
            pnLibraryReady = PnLibraryBootstrap.ensureInstalled(this, PnLibraryRuntime.MINIMUM_VERSION);
        } catch (Throwable failure) {
            getLogger().log(Level.WARNING, "Не удалось подготовить pnLibrary; pnAuth требует pnLibrary для запуска.", failure);
            pnLibraryReady = false;
        }
        PnAuthBungeeRuntime created = new PnAuthBungeeRuntime(this);
        runtime = created.onLoad() ? created : null;
        if (runtime != null) {
            PnAuthAccess.attach(runtime);
        }
    }

    @Override
    public void onEnable() {
        if (runtime == null) {
            return;
        }
        if (!pnLibraryReady) {
            getProxy().stop("pnAuth requires pnLibrary; restart after installation");
            return;
        }
        PnLibraryRuntime connected = connectPnLibrary();
        runtime.library(connected.context());
        runtime.observeApi(connected::bindApi);
        runtime.onEnable();
        if (runtime.isActive()) {
            connected.enabled("BungeeCord");
        }
    }

    private PnLibraryRuntime connectPnLibrary() {
        if (!pnLibraryReady) {
            throw new IllegalStateException("pnAuth requires pnLibrary; restart after installing it");
        }
        try {
            PnLibraryRuntime connected = PnLibraryRuntime.connect(this);
            pnLibrary = connected;
            connected.register(getDataFolder().toPath(), "BungeeCord", () -> Map.of("version", getDescription().getVersion()));
            if (runtime != null) {
                runtime.observeApi(connected::bindApi);
            }
            return connected;
        } catch (Throwable failure) {
            getLogger().log(Level.SEVERE, "pnLibrary не подключена к pnAuth; запуск pnAuth невозможен.", failure);
            closePnLibrary();
            throw new IllegalStateException("pnAuth requires pnLibrary", failure);
        }
    }

    private void closePnLibrary() {
        PnLibraryRuntime closing = pnLibrary;
        if (closing == null) {
            return;
        }
        pnLibrary = null;
        try {
            closing.close();
        } catch (Exception failure) {
            getLogger().log(Level.SEVERE, "pnAuth module shutdown failed", failure);
        }
    }

    @Override
    public void onDisable() {
        try {
            if (runtime != null) {
                PnAuthAccess.detach(runtime);
                runtime.close();
            }
        } catch (Exception failure) {
            if (pnLibrary != null) {
                pnLibrary.context().getLogger().with("component", "shutdown").error("pnAuth shutdown failed", failure);
            }
            throw failure;
        } finally {
            closePnLibrary();
        }
    }

    public String reloadConfiguration() {
        return runtime != null ? runtime.reloadConfiguration() : "pnAuth ещё не инициализирован.";
    }
}
