package ru.privatenull.pnauth.config

import org.pnfolder.pnlibrary.api.config.CommentPolicy
import org.pnfolder.pnlibrary.api.config.ConfigNamingStrategy
import org.pnfolder.pnlibrary.api.config.ConfigOptions
import org.pnfolder.pnlibrary.api.config.ConfigProblem
import org.pnfolder.pnlibrary.api.config.ConfigScope
import org.pnfolder.pnlibrary.api.config.MissingValuePolicy
import org.pnfolder.pnlibrary.api.logging.PnLogger
import ru.privatenull.pnauth.message.MessageFormat
import java.io.IOException
import java.nio.file.Path

/** Registers config.yml once in pnAuth's existing module scope. */
class PnAuthConfiguration(scope: ConfigScope, private val file: Path, private val validate: (AuthConfig) -> Unit = {}, logger: PnLogger? = null) {
    private val fallbackJdbcUrl = "jdbc:sqlite:" + file.toAbsolutePath().normalize().parent.resolve("auth.db")
    init {
        scope.serializer(MessageFormat::class.java, MessageFormatSerializer(logger?.with("component", "config")))
    }

    val document = scope.yaml(
        "config.yml",
        PnAuthYamlConfig::class.java,
        ::PnAuthYamlConfig,
        ConfigOptions.builder().naming(ConfigNamingStrategy.KEBAB_CASE)
            .missingValues(MissingValuePolicy.USE_DEFAULT).comments(CommentPolicy.PRESERVE)
            .migrations(AuthConfigSteps()).build(),
    ) { yaml ->
        try {
            validate(runtime(yaml))
            emptyList()
        } catch (error: Exception) {
            listOf(ConfigProblem("config.yml", error.message ?: "Invalid configuration"))
        }
    }

    @Throws(IOException::class)
    fun load(): AuthConfig = read { document.loadValue() }

    @Throws(IOException::class)
    fun reload(): AuthConfig = read { document.reloadValue() }

    private fun runtime(yaml: PnAuthYamlConfig): AuthConfig {
        AuthConfigSteps.prepareRuntime(yaml)
        return AuthConfig.fromYaml(yaml, file, fallbackJdbcUrl)
    }

    private fun read(load: () -> PnAuthYamlConfig): AuthConfig = try {
        runtime(load())
    } catch (error: RuntimeException) {
        throw IOException("Invalid pnAuth configuration at $file: ${error.message}", error)
    }
}
