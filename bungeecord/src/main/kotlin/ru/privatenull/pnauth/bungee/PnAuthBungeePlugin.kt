package ru.privatenull.pnauth.bungee

import net.md_5.bungee.api.plugin.Plugin
import org.pnfolder.pnlibrary.api.network.NetworkProxy
import org.pnfolder.pnlibrary.bungee.bootstrap.PnLibraryBootstrap
import ru.privatenull.pnauth.api.AuthApi
import ru.privatenull.pnauth.api.ExtensionKernel
import ru.privatenull.pnauth.integration.PnLibraryRuntime
import ru.privatenull.pnauth.platform.AuthEnvironment
import java.util.logging.Level

class PnAuthBungeePlugin : Plugin() {
    private var runtime: PnAuthBungeeRuntime? = null
    private var pnLibraryReady = false
    private var pnLibrary: PnLibraryRuntime? = null

    override fun onLoad() {
        pnLibraryReady = try {
            PnLibraryBootstrap.ensureInstalled(this, PnLibraryRuntime.MINIMUM_VERSION)
        } catch (failure: Throwable) {
            logger.log(Level.WARNING, "Не удалось подготовить pnLibrary; pnAuth требует pnLibrary для запуска.", failure)
            false
        }
        val created = PnAuthBungeeRuntime.builder().plugin(this).build()
        runtime = if (created.onLoad()) created else null
    }

    override fun onEnable() {
        if (runtime == null) return
        if (!pnLibraryReady) {
            proxy.stop("pnAuth requires pnLibrary; restart after installation")
            return
        }
        val connected = connectPnLibrary()
        runtime?.library(connected.context())
        runtime?.observeApi(connected::bindApi)
        runtime?.onEnable()
        connected.enabled("BungeeCord")
    }

    private fun connectPnLibrary(): PnLibraryRuntime {
        check(pnLibraryReady) { "pnAuth requires pnLibrary; restart after installing it" }
        try {
            val connected = PnLibraryRuntime.connect(this)
            pnLibrary = connected
            connected.register(dataFolder.toPath(), "BungeeCord") { mapOf("version" to description.version) }
            runtime?.observeApi(connected::bindApi)
            return connected
        } catch (failure: Throwable) {
            logger.log(Level.SEVERE, "pnLibrary не подключена к pnAuth; запуск pnAuth невозможен.", failure)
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
            logger.log(Level.SEVERE, "pnAuth module shutdown failed", failure)
        }
    }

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

    fun getApi(): AuthApi? = runtime?.api()

    fun getKernel(): ExtensionKernel? = runtime?.kernel()

    fun getPlatform(): AuthEnvironment? = runtime?.platform()

    fun getNetwork(): NetworkProxy? = runtime?.proxy()

    fun reloadConfiguration(): String = runtime?.reloadConfiguration()
        ?: "pnAuth ещё не инициализирован."
}
