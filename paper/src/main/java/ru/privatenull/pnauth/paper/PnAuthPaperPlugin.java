package ru.privatenull.pnauth.paper;

import ru.privatenull.pnauth.paper.listener.PnLibraryLifecycleListener;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.pnfolder.pnlibrary.bukkit.bootstrap.PnLibraryBootstrap;
import ru.privatenull.pnauth.api.PnAuthAccess;
import ru.privatenull.pnauth.config.settings.HttpSettings;
import ru.privatenull.pnauth.dependency.PacketEventsBootstrap;
import ru.privatenull.pnauth.integration.PnLibraryRuntime;

import java.util.Map;
import java.util.logging.Level;

/** Paper/Folia bootstrap. All reusable behavior remains in the shared module. */
@SuppressWarnings("deprecation")
public class PnAuthPaperPlugin extends JavaPlugin {
    static {
        HttpSettings.ensureProxyTunnelingAllowed();
    }

    private PnAuthPaperRuntime runtime;
    private boolean dependencyReady;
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
        PacketEventsBootstrap.Result result;
        try {
            result = PacketEventsBootstrap.ensure(
                PacketEventsBootstrap.Platform.PAPER,
                getDataFolder().toPath(),
                getDataFolder().toPath().getParent(),
                message -> getLogger().info(message)
            );
        } catch (RuntimeException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException("pnAuth could not be initialized", exception);
        }
        if (result == PacketEventsBootstrap.Result.INSTALLED_RESTART_REQUIRED) {
            PacketEventsBootstrap.logRestartNotice(PacketEventsBootstrap.Platform.PAPER, getLogger()::warning);
            Bukkit.shutdown();
            return;
        }
        dependencyReady = true;
    }

    @Override
    public void onEnable() {
        if (!dependencyReady) {
            return;
        }
        Plugin packetEvents = getServer().getPluginManager().getPlugin("packetevents");
        if (packetEvents == null) {
            throw new IllegalStateException("PacketEvents is not loaded; enable auto-install or install it manually");
        }
        if (!packetEvents.isEnabled()) {
            throw new IllegalStateException("PacketEvents must be enabled before pnAuth");
        }
        if (!pnLibraryReady) {
            Bukkit.shutdown();
            return;
        }
        PnLibraryRuntime connected = connectPnLibrary();
        PnAuthPaperRuntime created = new PnAuthPaperRuntime(this).library(connected.context());
        runtime = created;
        PnAuthAccess.attach(created);
        created.observeApi(connected::bindApi);
        created.onEnable();
        if (created.isActive()) {
            connected.enabled("Paper");
        }
    }

    private PnLibraryRuntime connectPnLibrary() {
        if (!pnLibraryReady) {
            throw new IllegalStateException("pnAuth requires pnLibrary; restart after installing it");
        }
        try {
            PnLibraryRuntime connected = PnLibraryRuntime.connect(this);
            pnLibrary = connected;
            connected.register(
                getDataFolder().toPath(),
                "Paper",
                () -> Map.of("version", getDescription().getVersion(), "folia", isFolia())
            );
            if (runtime != null) {
                runtime.observeApi(connected::bindApi);
            }
            getServer().getPluginManager().registerEvents(new PnLibraryLifecycleListener(this), this);
            return connected;
        } catch (Throwable failure) {
            getLogger().log(Level.SEVERE, "pnLibrary не подключена к pnAuth; запуск pnAuth невозможен.", failure);
            closePnLibrary();
            throw new IllegalStateException("pnAuth requires pnLibrary", failure);
        }
    }

    public void closePnLibrary() {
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

    private boolean isFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (Throwable ignored) {
            return false;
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
