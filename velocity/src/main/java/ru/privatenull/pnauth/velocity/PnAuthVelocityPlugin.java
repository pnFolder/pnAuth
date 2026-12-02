package ru.privatenull.pnauth.velocity;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.plugin.Dependency;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import net.kyori.adventure.text.Component;
import org.pnfolder.pnlibrary.velocity.bootstrap.PnLibraryBootstrap;
import org.slf4j.Logger;
import ru.privatenull.pnauth.api.PnAuthAccess;
import ru.privatenull.pnauth.integration.PnLibraryRuntime;

import java.nio.file.Path;
import java.util.Map;

@Plugin(
    id = "pnauth",
    name = "pnAuth",
    version = PnAuthBuild.VERSION,
    authors = {"privatenull"},
    dependencies = {
        @Dependency(id = "packetevents", optional = true),
        @Dependency(id = "pnlibrary", optional = true)
    }
)
public class PnAuthVelocityPlugin {
    private final ProxyServer proxy;
    private final Logger logger;
    private final Path dataDirectory;
    private PnAuthVelocityRuntime runtime;
    private PnLibraryRuntime pnLibrary;

    @Inject
    public PnAuthVelocityPlugin(ProxyServer proxy, Logger logger, @DataDirectory Path dataDirectory) {
        this.proxy = proxy;
        this.logger = logger;
        this.dataDirectory = dataDirectory;
    }

    @Subscribe
    public void onProxyInitialization(ProxyInitializeEvent event) {
        boolean pnLibraryReady;
        try {
            pnLibraryReady = PnLibraryBootstrap.ensureInstalled(proxy, this, PnLibraryRuntime.MINIMUM_VERSION);
        } catch (Throwable failure) {
            logger.warn("Не удалось подготовить pnLibrary; pnAuth требует pnLibrary для запуска.", failure);
            pnLibraryReady = false;
        }
        if (!pnLibraryReady) {
            proxy.shutdown(Component.text("pnAuth requires pnLibrary; restart after installation"));
            return;
        }
        PnLibraryRuntime connected = connectPnLibrary();
        PnAuthVelocityRuntime created = PnAuthVelocityRuntime.builder()
            .owner(this)
            .proxy(proxy)
            .dataDirectory(dataDirectory)
            .build()
            .library(connected.context());
        runtime = created;
        PnAuthAccess.attach(created);
        created.observeApi(connected::bindApi);
        created.onProxyInitialization();
        connected.enabled("Velocity");
    }

    private PnLibraryRuntime connectPnLibrary() {
        try {
            PnLibraryRuntime connected = PnLibraryRuntime.connect(this);
            pnLibrary = connected;
            connected.register(dataDirectory, "Velocity", () -> Map.of("version", PnAuthBuild.VERSION));
            if (runtime != null) {
                runtime.observeApi(connected::bindApi);
            }
            return connected;
        } catch (Throwable failure) {
            logger.warn("pnLibrary не подключена к pnAuth; запуск pnAuth невозможен.", failure);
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
            logger.error("pnAuth module shutdown failed", failure);
        }
    }

    @Subscribe
    public void onDisconnect(DisconnectEvent event) {
        if (runtime != null) {
            runtime.onDisconnect(event);
        }
    }

    @Subscribe
    public void onProxyShutdown(ProxyShutdownEvent event) {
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
}
