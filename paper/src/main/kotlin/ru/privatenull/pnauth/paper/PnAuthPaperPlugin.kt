package ru.privatenull.pnauth.paper

import org.bukkit.Bukkit
import org.bukkit.plugin.java.JavaPlugin
import org.pnfolder.pnlibrary.bukkit.bootstrap.PnLibraryBootstrap
import ru.privatenull.pnauth.api.AuthApi
import ru.privatenull.pnauth.api.ExtensionKernel
import ru.privatenull.pnauth.dependency.PacketEventsBootstrap
import ru.privatenull.pnauth.integration.PnLibraryRuntime
import ru.privatenull.pnauth.platform.AuthEnvironment
import java.util.logging.Level

/** Paper/Folia bootstrap. All reusable behavior remains in the shared module. */
class PnAuthPaperPlugin : JavaPlugin() {
    private var runtime: PnAuthPaperRuntime? = null
    private var dependencyReady = false
    private var pnLibraryReady = false
    private var pnLibrary: PnLibraryRuntime? = null

    override fun onLoad() {
        pnLibraryReady = try {
            PnLibraryBootstrap.ensureInstalled(this, PnLibraryRuntime.MINIMUM_VERSION)
        } catch (failure: Throwable) {
            logger.log(Level.WARNING, "Не удалось подготовить pnLibrary; pnAuth требует pnLibrary для запуска.", failure)
            false
        }
        val result = PacketEventsBootstrap.ensure(
            PacketEventsBootstrap.Platform.PAPER,
            dataFolder.toPath(),
            dataFolder.toPath().parent,
        ) { message -> logger.info(message) }
        if (result == PacketEventsBootstrap.Result.INSTALLED_RESTART_REQUIRED) {
            PacketEventsBootstrap.logRestartNotice(PacketEventsBootstrap.Platform.PAPER, logger::warning)
            Bukkit.shutdown()
            return
        }
        dependencyReady = true
    }

    override fun onEnable() {
        if (!dependencyReady) return
        val packetEvents = server.pluginManager.getPlugin("packetevents")
            ?: throw IllegalStateException("PacketEvents is not loaded; enable auto-install or install it manually")
        if (!packetEvents.isEnabled) {
            throw IllegalStateException("PacketEvents must be enabled before pnAuth")
        }
        if (!pnLibraryReady) {
            Bukkit.shutdown()
            return
        }
        val connected = connectPnLibrary()
        val created = PnAuthPaperRuntime.builder().plugin(this).build().library(connected.context())
        runtime = created
        created.observeApi(connected::bindApi)
        created.onEnable()
        connected.enabled("Paper")
    }

    private fun connectPnLibrary(): PnLibraryRuntime {
        check(pnLibraryReady) { "pnAuth requires pnLibrary; restart after installing it" }
        try {
            val connected = PnLibraryRuntime.connect(this)
            pnLibrary = connected
            connected.register(dataFolder.toPath(), "Paper") {
                mapOf("version" to description.version, "folia" to isFolia())
            }
            runtime?.observeApi(connected::bindApi)
            server.pluginManager.registerEvents(PnLibraryLifecycleListener(this), this)
            return connected
        } catch (failure: Throwable) {
            logger.log(Level.SEVERE, "pnLibrary не подключена к pnAuth; запуск pnAuth невозможен.", failure)
            closePnLibrary()
            throw IllegalStateException("pnAuth requires pnLibrary", failure)
        }
    }

    internal fun closePnLibrary() {
        val closing = pnLibrary ?: return
        pnLibrary = null
        try {
            closing.close()
        } catch (failure: Exception) {
            logger.log(Level.SEVERE, "pnAuth module shutdown failed", failure)
        }
    }

    private fun isFolia(): Boolean = runCatching {
        Class.forName("io.papermc.paper.threadedregions.RegionizedServer")
    }.isSuccess

    override fun onDisable() {
        try {
            runtime?.close()
        } catch (failure: Exception) {
            pnLibrary?.context()?.logger?.with("component", "shutdown")?.error("pnAuth shutdown failed", failure)
            throw failure
        } finally {
            closePnLibrary()
        }
    }

    /** Returns the authentication API for plugins which explicitly need auth operations. */
    fun getApi(): AuthApi? = runtime?.api()

    /** Returns the generic extension kernel. */
    fun getKernel(): ExtensionKernel? = runtime?.kernel()

    /** Returns the platform-neutral player API. */
    fun getPlatform(): AuthEnvironment? = runtime?.platform()

    fun reloadConfiguration(): String = runtime?.reloadConfiguration()
        ?: "pnAuth ещё не инициализирован."
}
