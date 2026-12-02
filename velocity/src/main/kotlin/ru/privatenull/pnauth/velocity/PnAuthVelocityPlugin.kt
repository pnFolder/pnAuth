package ru.privatenull.pnauth.velocity

import com.google.inject.Inject
import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.connection.DisconnectEvent
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent
import com.velocitypowered.api.plugin.Dependency
import com.velocitypowered.api.plugin.Plugin
import com.velocitypowered.api.plugin.annotation.DataDirectory
import com.velocitypowered.api.proxy.ProxyServer
import org.pnfolder.pnlibrary.api.network.NetworkProxy
import org.pnfolder.pnlibrary.velocity.bootstrap.PnLibraryBootstrap
import org.slf4j.Logger
import ru.privatenull.pnauth.api.AuthApi
import ru.privatenull.pnauth.api.ExtensionKernel
import ru.privatenull.pnauth.integration.PnLibraryRuntime
import ru.privatenull.pnauth.platform.AuthEnvironment
import java.nio.file.Path

@Plugin(
    id = "pnauth",
    name = "pnAuth",
    version = PnAuthBuild.VERSION,
    authors = ["privatenull"],
    dependencies = [Dependency(id = "packetevents", optional = true), Dependency(id = "pnlibrary", optional = true)],
)
class PnAuthVelocityPlugin @Inject constructor(private val proxy: ProxyServer, private val logger: Logger, @DataDirectory private val dataDirectory: Path) {
    private var runtime: PnAuthVelocityRuntime? = null
    private var pnLibrary: PnLibraryRuntime? = null

    @Subscribe
    fun onProxyInitialization(event: ProxyInitializeEvent) {
        val pnLibraryReady = try {
            PnLibraryBootstrap.ensureInstalled(proxy, this, PnLibraryRuntime.MINIMUM_VERSION)
        } catch (failure: Throwable) {
            logger.warn("Не удалось подготовить pnLibrary; pnAuth требует pnLibrary для запуска.", failure)
            false
        }
        if (!pnLibraryReady) {
            proxy.shutdown(net.kyori.adventure.text.Component.text("pnAuth requires pnLibrary; restart after installation"))
            return
        }
        val connected = connectPnLibrary()
        val created = PnAuthVelocityRuntime.builder()
            .owner(this)
            .proxy(proxy)
            .dataDirectory(dataDirectory)
            .build().library(connected.context())
        runtime = created
        created.observeApi(connected::bindApi)
        created.onProxyInitialization()
        connected.enabled("Velocity")
    }

    private fun connectPnLibrary(): PnLibraryRuntime {
        try {
            val connected = PnLibraryRuntime.connect(this)
            pnLibrary = connected
            connected.register(dataDirectory, "Velocity") { mapOf("version" to PnAuthBuild.VERSION) }
            runtime?.observeApi(connected::bindApi)
            return connected
        } catch (failure: Throwable) {
            logger.warn("pnLibrary не подключена к pnAuth; запуск pnAuth невозможен.", failure)
            closePnLibrary()
            throw IllegalStateException("pnAuth requires pnLibrary", failure)
        }
    }

    private fun closePnLibrary() {
        val closing = pnLibrary ?: return
        pnLibrary = null
        try {
            closing.close()
        } catch (failure: Exception) {
            logger.error("pnAuth module shutdown failed", failure)
        }
    }

    @Subscribe
    fun onDisconnect(event: DisconnectEvent) {
        runtime?.onDisconnect(event)
    }

    @Subscribe
    fun onProxyShutdown(event: ProxyShutdownEvent) {
        try {
            runtime?.close()
        } catch (failure: Exception) {
            pnLibrary?.context()?.logger?.with("component", "shutdown")?.error("pnAuth shutdown failed", failure)
            throw failure
        } finally {
            closePnLibrary()
        }
    }

    fun getApi(): AuthApi? = runtime?.api()

    fun getKernel(): ExtensionKernel? = runtime?.kernel()

    fun getPlatform(): AuthEnvironment? = runtime?.platform()

    fun getNetwork(): NetworkProxy? = runtime?.proxy()
}
