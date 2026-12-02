package ru.privatenull.pnauth.integration

import org.pnfolder.pnlibrary.api.diagnostics.DiagnosticConfiguration
import org.pnfolder.pnlibrary.api.diagnostics.report.DiagnosticContainer
import org.pnfolder.pnlibrary.api.platform.PlatformType
import org.pnfolder.pnlibrary.api.plugin.ModuleContext
import org.pnfolder.pnlibrary.api.plugin.PluginRegistration
import org.pnfolder.pnlibrary.api.remote.RemotePolicySettings
import org.pnfolder.pnlibrary.api.remote.result.PolicyErrorAction
import org.pnfolder.pnlibrary.api.runtime.PnLibrary
import org.pnfolder.pnlibrary.api.runtime.PnLibraryProvider
import org.pnfolder.pnlibrary.api.tasks.TaskHandle
import org.pnfolder.pnlibrary.api.tasks.spec.TaskExecution
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec
import ru.privatenull.pnauth.api.AuthApi
import ru.privatenull.pnauth.message.MessageComponents
import ru.privatenull.pnauth.service.AuthService
import ru.privatenull.pnauth.velocity.PnAuthBuild
import java.nio.file.Path
import java.time.Duration
import java.util.function.Supplier

/**
 * pnLibrary integration shared by BungeeCord, Velocity and Paper. Loaded only after the pnLibrary bootstrap
 * confirmed that a suitable runtime is installed. Commands, events and tasks belong to this module.
 */
class PnLibraryRuntime private constructor(private val owner: Any, private val runtime: PnLibrary) : AutoCloseable {
    private var registration: PluginRegistration? = null
    private var module: ModuleContext? = null

    @Volatile private var auth: AuthApi? = null
    private var maintenance: TaskHandle? = null

    /** Registers pnAuth with the policy, diagnostics and update services. */
    fun register(dataFolder: Path, platform: String, snapshot: Supplier<Map<String, Any?>>) {
        check(registration == null) { "pnAuth уже зарегистрирован в pnLibrary" }
        val created = runtime.plugins.register(owner) { builder ->
            // bStats держит отдельный проект на каждую платформу; без ID платформы метрики не включаются.
            builder.metrics { m -> m.bStats(BSTATS_PROJECT_IDS) }
            builder
                // A policy that cannot be checked (offline, JRE without a compiler) never stops pnAuth;
                // only an explicit denial from the policy does.
                .remotePolicy(
                    RemotePolicySettings.builder()
                        .source(POLICY_SOURCE)
                        .onError(PolicyErrorAction.KEEP_RUNNING)
                        .build(),
                )
                .updates("pnFolder", "pnAuth") { updater ->
                    updater
                        .artifact(ARTIFACT_PATTERN, 17)
                }
        }
        registration = created
        try {
            module = created.registerModule(MODULE_ID) { setup ->
                setup.diagnostics(
                    dataFolder,
                    DiagnosticContainer.builder(MODULE_ID)
                        .snapshot {
                            linkedMapOf<String, Any?>(
                                "platform" to platform,
                                "apiAvailable" to (auth != null),
                            ).apply {
                                putAll(snapshot.get())
                                (auth as? AuthService)?.let { put("auth", it.diagnosticSnapshot()) }
                            }
                        }
                        .configuration(DiagnosticConfiguration.builder("config.yml").secretKeyRegex(SECRET_KEYS).build())
                        .build(),
                )
            }
            MessageComponents.logging(context().logger.with("component", "messages"))
            maintenance = requireNotNull(module).tasks.schedule(
                TaskSpec.builder()
                    .key("pnauth:maintenance").execution(TaskExecution.async())
                    .delay(Duration.ofMinutes(1)).interval(Duration.ofMinutes(1))
                    .action { (auth as? AuthService)?.maintenance() }.build(),
            )
        } catch (failure: RuntimeException) {
            MessageComponents.logging(null)
            module = null
            closeRegistration()
            throw failure
        }
    }

    fun context(): ModuleContext = requireNotNull(module) { "pnAuth module is not registered" }

    @Synchronized
    fun bindApi(api: AuthApi?) {
        val context = module ?: return
        auth = api
        if (context.isClosed) return
        context.services.unregister(AuthApi::class.java)
        if (api != null) context.services.register(AuthApi::class.java, api)
    }

    /** Prints the "enabled" card in the console. */
    fun enabled(platform: String) {
        if (auth == null) {
            context().logger.critical("pnAuth initialization did not produce an active authentication service")
            return
        }
        module?.lifecycle?.enabled()
            ?.ok("Платформа", platform)
            ?.show()
    }

    @Synchronized
    override fun close() {
        bindApi(null)
        auth = null
        maintenance?.cancel()
        maintenance = null
        val closing = module
        module = null
        try {
            if (closing != null && !closing.isClosed) closing.lifecycle.disabled().show()
        } finally {
            MessageComponents.logging(null)
            closeRegistration()
        }
    }

    private fun closeRegistration() {
        val closing = registration
        registration = null
        if (closing != null && !closing.isClosed) closing.close()
    }

    companion object {
        const val MINIMUM_VERSION = PnAuthBuild.PN_LIBRARY_VERSION
        private const val MODULE_ID = "pnauth"

        // Ключ - название платформы, которое передаёт плагин; у каждой платформы свой проект в bStats.
        private val BSTATS_PROJECT_IDS: Map<PlatformType, Int> = mapOf(
            PlatformType.BUKKIT to 35046,
            PlatformType.BUNGEECORD to 35051,
            PlatformType.VELOCITY to 35052,
        )
        private const val FASTSTATS_TOKEN = "0ae096b755bac35d7d14ed4c3e47110e"
        private const val POLICY_SOURCE =
            "https://raw.githubusercontent.com/pnFolder/pnlibrary-policy/main/.pnlibrary/policies/PnAuthPolicy.java"
        private const val ARTIFACT_PATTERN = "(?i)^pnAuth-[0-9].*[.]jar$"
        private const val SECRET_KEYS =
            "(?i).*(password|passwd|secret|token|key|salt|uri|url|user(name)?|webhook|api)$"

        @JvmStatic
        fun connect(owner: Any): PnLibraryRuntime {
            val runtime = PnLibraryProvider.get()
            check(runtime.isAtLeastVersion(MINIMUM_VERSION)) {
                "pnAuth требует pnLibrary $MINIMUM_VERSION или новее, установлена ${runtime.version}"
            }
            return PnLibraryRuntime(owner, runtime)
        }
    }
}
