package ru.privatenull.pnauth.config

import org.pnfolder.pnlibrary.api.config.ConfigDocument
import org.pnfolder.pnlibrary.api.config.ConfigSteps
import java.util.Locale

internal class AuthConfigSteps : ConfigSteps<PnAuthYamlConfig>() {
    init {
        version(2) { }
    }

    override fun applyTo(document: ConfigDocument, fromVersion: Int): MutableList<Int> {
        // A no-op migration would re-render YAML and discard administrator comments.
        if (fromVersion >= latestVersion || !migrateRoutes(document)) return mutableListOf()
        return super.applyTo(document, fromVersion)
    }

    private fun migrateRoutes(document: ConfigDocument): Boolean {
        val rawServers = document.get("servers") as? Map<*, *> ?: return false
        if (rawServers.containsKey("auth") || rawServers.containsKey("backend")) return false
        val legacyKeys = setOf(
            "auth-server",
            "auth-servers",
            "backend-server",
            "backend-servers",
            "max-players-per-server",
            "server-limits",
        )
        if (rawServers.keys.none { it?.toString() in legacyKeys }) return false
        val defaultOnline = (rawServers["max-players-per-server"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 100
        val limits = LinkedHashMap<String, Int>()
        (rawServers["server-limits"] as? Map<*, *>)?.forEach { (key, value) ->
            val name = key?.toString()?.trim().orEmpty()
            val limit = (value as? Number)?.toInt()
            if (name.isNotEmpty() && limit != null && limit > 0) limits[name.lowercase(Locale.ROOT)] = limit
        }
        fun targets(singleKey: String, listKey: String, fallback: String): List<Map<String, Any>> {
            val multiple = (rawServers[listKey] as? Collection<*>)?.mapNotNull {
                it?.toString()?.trim()?.takeIf(String::isNotEmpty)
            }.orEmpty()
            val names = multiple.ifEmpty { listOf(rawServers[singleKey]?.toString()?.trim().orEmpty().ifEmpty { fallback }) }
            return names.distinctBy { it.lowercase(Locale.ROOT) }.map { name ->
                linkedMapOf("server" to name, "online" to (limits[name.lowercase(Locale.ROOT)] ?: defaultOnline))
            }
        }
        document.set("servers.auth", targets("auth-server", "auth-servers", "auth"))
        document.set("servers.backend", targets("backend-server", "backend-servers", "hub"))
        legacyKeys.forEach { document.remove("servers.$it") }
        return true
    }

    companion object {
        fun prepareRuntime(yaml: PnAuthYamlConfig) {
            migrateProcessingAnimationDefaults(yaml)
            AuthConfig.migrateLegacyPicoLimboSource(yaml.limbo)
        }

        /** Replaces only known historical presets; user-authored animations remain untouched. */
        private fun migrateProcessingAnimationDefaults(yaml: PnAuthYamlConfig) {
            if (yaml.configVersion >= 12) return
            val animation = yaml.ui.processingTitle.animation
            val timings = yaml.ui.processingTitle.timings
            val oldFrames = listOf(
                "<gradient:#d8b4fe:#f0abfc><bold>{text}</bold></gradient>",
                "<gradient:#f0abfc:#c4b5fd><bold>{text}</bold></gradient>",
                "<gradient:#c4b5fd:#d8b4fe><bold>{text}</bold></gradient>",
            )
            if (animation.type.equals("FRAMES", ignoreCase = true) && animation.frames == oldFrames &&
                timings.frameIntervalTicks == 3
            ) {
                animation.type = "GRADIENT"
                animation.colors = listOf("#8b5cf6", "#c084fc", "#38bdf8")
                animation.frameCount = 18
                timings.frameIntervalTicks = 4
            }
            if (animation.type.equals("GRADIENT", ignoreCase = true) &&
                animation.colors == listOf("#8b5cf6", "#c084fc", "#38bdf8") &&
                animation.frameCount == 18 && timings.frameIntervalTicks == 4
            ) {
                animation.colors = listOf("#7c3aed", "#a855f7", "#ec4899", "#38bdf8", "#7c3aed")
                animation.frameCount = 36
            }
            if (animation.type.equals("GRADIENT", ignoreCase = true) &&
                animation.colors == listOf("#7c3aed", "#a855f7", "#ec4899", "#38bdf8", "#7c3aed") &&
                animation.frameCount == 36 && timings.frameIntervalTicks == 4
            ) {
                animation.colors = listOf("#7c3aed", "#a855f7", "#6366f1", "#38bdf8", "#7c3aed")
                animation.frameCount = 48
                timings.frameIntervalTicks = 2
            }
        }
    }
}
