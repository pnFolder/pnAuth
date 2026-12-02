package ru.privatenull.pnauth.limbo

import ru.privatenull.pnauth.config.settings.LimboSettings
import java.nio.file.Path
import java.util.concurrent.ExecutorService

@JvmRecord
data class LimboServerContext(val dataDirectory: Path, val settings: LimboSettings, val executor: ExecutorService? = null)
