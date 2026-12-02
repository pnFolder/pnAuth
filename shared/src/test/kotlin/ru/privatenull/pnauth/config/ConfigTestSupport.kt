package ru.privatenull.pnauth.config

import org.junit.jupiter.api.AfterEach
import org.pnfolder.pnlibrary.config.ManagedConfigFile
import org.pnfolder.pnlibrary.config.YamlConfigurations
import org.pnfolder.pnlibrary.spi.platform.plugin.PlatformOwnership
import java.nio.file.Path
import java.util.function.Function

open class ConfigTestSupport {
    protected val registrations = ArrayList<ManagedConfigFile>()
    private val services = ArrayList<YamlConfigurations>()

    protected fun configuration(
        file: Path,
        logger: org.pnfolder.pnlibrary.api.logging.PnLogger? = null,
        validate: (AuthConfig) -> Unit = {},
    ): PnAuthConfiguration {
        val service = YamlConfigurations(object : PlatformOwnership {
            override fun ownerDataFolder(owner: Any): Path = file.parent
            override fun ownerDetails(owner: Any): Map<String, String> = mapOf("id" to "pnauth-test")
        })
        service.fileListener = Function { file ->
            registrations.add(file)
            AutoCloseable { registrations.remove(file) }
        }
        services.add(service)
        return PnAuthConfiguration(service.scope(this), file, validate, logger)
    }

    protected fun loadConfig(file: Path): AuthConfig = configuration(file).load()

    @AfterEach
    fun closeConfigurations() {
        services.asReversed().forEach { it.close() }
    }
}
