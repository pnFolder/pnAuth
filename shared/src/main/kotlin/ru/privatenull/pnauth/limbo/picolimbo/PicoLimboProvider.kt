package ru.privatenull.pnauth.limbo.picolimbo

import ru.privatenull.pnauth.limbo.LimboServer
import ru.privatenull.pnauth.limbo.LimboServerContext
import ru.privatenull.pnauth.limbo.LimboServerProvider
import java.nio.file.Files

class PicoLimboProvider : LimboServerProvider {
    override fun id(): String = "pico"

    override fun create(context: LimboServerContext): LimboServer {
        val store = PicoLimboConfigStore()
        val limboFolder = context.dataDirectory.resolve("limbo")
        Files.createDirectories(limboFolder)
        val configFile = limboFolder.resolve("pico_limbo.toml")
        val config = if (Files.exists(configFile)) store.load(configFile) else PicoLimboConfig()
        return PicoLimboServer(limboFolder, limboFolder, context.settings, config, context.executor)
    }
}
