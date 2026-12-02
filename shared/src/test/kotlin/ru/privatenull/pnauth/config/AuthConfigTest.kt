package ru.privatenull.pnauth.config

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import ru.privatenull.pnauth.config.settings.LimboSettings
import ru.privatenull.pnauth.config.settings.ProcessingTitleSettings
import ru.privatenull.pnauth.message.MessageFormat
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

class AuthConfigTest : ConfigTestSupport() {
    @Test
    fun invalidReloadRetainsTheLastValidatedLibraryValue(@TempDir directory: Path) {
        val file = directory.resolve("config.yml")
        val config = configuration(file)
        config.load()
        for (invalid in listOf("locale: [broken", "locale: unknown-locale\n")) {
            Files.writeString(file, invalid)
            assertThrows(IOException::class.java) { config.reload() }
            assertEquals("ru", config.document.value.locale)
            assertEquals(invalid, Files.readString(file))
        }
        Files.writeString(file, "locale: en\n")
        assertEquals("en", config.reload().locale)
        assertEquals("en", config.document.value.locale)
    }

    @Test
    fun nativeValidationAlsoPreservesTheLastLibraryValue(@TempDir directory: Path) {
        val file = directory.resolve("config.yml")
        val config = configuration(file) { require(it.locale != "en") { "Native target unavailable" } }
        config.load()
        Files.writeString(file, "locale: en\n")
        assertThrows(IOException::class.java) { config.reload() }
        assertEquals("ru", config.document.value.locale)
    }

    @Test
    fun registeredFileHasSecretMetadataAndFollowsScopeLifetime(@TempDir directory: Path) {
        val file = directory.resolve("config.yml")
        val config = configuration(file)
        config.load()
        assertEquals("pnauth-test", config.document.id!!.plugin.value)
        assertEquals("main", config.document.id!!.module.value)
        assertEquals("config.yml", config.document.id!!.path)
        assertTrue(
            registrations.single().secretPaths.containsAll(
                listOf(
                    "database.password",
                    "database.mysql.password",
                    "external-verification.telegram.bot-token",
                    "external-verification.discord.webhook-url",
                    "cluster.hub.client-secret",
                    "cluster.redis.uri",
                ),
            ),
        )
        val contents = Files.readString(file)
        closeConfigurations()
        assertFalse(config.document.isLoaded)
        assertTrue(registrations.isEmpty())
        assertEquals(contents, Files.readString(file))
    }

    @Test
    fun createsReadableDefaultConfiguration(@TempDir directory: Path) {
        val config = loadConfig(directory.resolve("config.yml"))

        assertEquals("ru", config.locale)
        assertTrue(config.storage.url.endsWith("auth.db"))
        assertTrue(config.security.isUsernameValid("Player_123"))
        assertFalse(config.security.isUsernameValid("bad name"))
        assertFalse(config.security.isPasswordValid("1234567"))
        assertTrue(config.proxy.requireServerAuth)
        val generated = Files.readString(directory.resolve("config.yml"))
        assertTrue(generated.contains("servers:"))
        assertTrue(generated.contains("security:"))
        assertTrue(generated.contains("Поддерживаемые значения: ru, en"))
        assertTrue(generated.contains("limbo:"))
        assertTrue(generated.contains("messages:"))
        assertTrue(generated.contains("processing-title:"))
        assertTrue(generated.contains("reopen-on-failure:"))
        assertEquals(ProcessingTitleSettings.Type.GRADIENT, config.processingTitle.animation.type)
        assertEquals(48, config.processingTitle.animation.frameCount)
        assertEquals(100L, config.processingTitle.timings.frameInterval.toMillis())
        assertFalse(config.features.dialogs.reopenOnFailure)
        assertEquals(MessageFormat.MINI_MESSAGE, config.messageFormat)
    }

    @Test
    fun configManagerCreatesDocumentedConfigurationAndNeverRewritesExistingFile(@TempDir directory: Path) {
        val configFile = directory.resolve("config.yml")
        val manager = configuration(configFile)

        val created = manager.load()
        val generated = Files.readString(configFile)

        assertEquals("ru", created.locale)
        assertTrue(generated.contains("config-version"))
        assertTrue(generated.contains("Версия схемы"))
        Files.list(directory).use { files ->
            assertFalse(files.anyMatch { it.fileName.toString().endsWith(".tmp") })
        }

        val edited = "locale: en\nmessages:\n  format: PLAIN\n"
        Files.writeString(configFile, edited)
        val updated = manager.load()

        assertEquals("en", updated.locale)
        assertEquals(MessageFormat.PLAIN, updated.messageFormat)
        assertEquals(edited, Files.readString(configFile))
        assertFalse(Files.exists(configFile.resolveSibling("config.yml.bak")))
    }

    @Test
    fun legacyMigrationKeepsUnknownValuesAndThenLeavesTheFileStable(@TempDir directory: Path) {
        val configFile = directory.resolve("config.yml")
        val original = """
            # This comment and the custom ordering must survive every reload.
            locale: en
            config-version: 2
            unknown-extension-setting: keep-me
            servers:
              backend-server: custom-hub
              auth-server: custom-auth
        """.trimIndent()
        Files.writeString(configFile, original)
        val manager = configuration(configFile)

        manager.load()
        val migrated = Files.readString(configFile)
        assertTrue(migrated.contains("unknown-extension-setting: keep-me"))
        Files.list(directory).use { files ->
            assertTrue(files.filter { it.fileName.toString().endsWith(".bak") }.anyMatch { Files.readString(it).trimEnd() == original.trimEnd() })
        }

        repeat(5) {
            val loaded = manager.load()
            assertEquals(listOf("custom-auth"), loaded.proxy.authServers)
            assertEquals(listOf("custom-hub"), loaded.proxy.backendServers)
            assertEquals(migrated, Files.readString(configFile))
        }

        Files.list(directory).use { files ->
            assertFalse(files.anyMatch { it.fileName.toString().endsWith(".tmp") })
        }
    }

    @Test
    fun invalidYamlFailsWithoutTouchingSourceOrLeavingTemporaryFiles(@TempDir directory: Path) {
        val configFile = directory.resolve("config.yml")
        val invalid = "locale: [this is not closed\n"
        Files.writeString(configFile, invalid)

        assertThrows(IOException::class.java) {
            configuration(configFile).load()
        }

        assertEquals(invalid, Files.readString(configFile))
        Files.list(directory).use { files ->
            assertFalse(files.anyMatch { it.fileName.toString().endsWith(".tmp") })
        }
    }

    @Test
    fun appliesOlderSchemaDefaultsWithoutRewritingUserFile(@TempDir directory: Path) {
        val configFile = directory.resolve("config.yml")
        val original = "config-version: 1\nlocale: en\n"
        Files.writeString(configFile, original)

        val loaded = configuration(configFile).load()

        assertEquals("en", loaded.locale)
        assertEquals(original, Files.readString(configFile))
        assertFalse(Files.exists(configFile.resolveSibling("config.yml.bak")))
    }

    @Test
    fun suppliesMissingRuntimeDefaultsWithoutRepairingUserFile(@TempDir directory: Path) {
        val configFile = directory.resolve("config.yml")
        val original = """
            config-version: 3
            locale: en
            features:
              totp:
                setup-lifetime-seconds: 300
        """.trimIndent()
        Files.writeString(configFile, original)

        val loaded = configuration(configFile).load()

        assertFalse(loaded.features.restoreSessionOnSameIp)
        assertEquals(original, Files.readString(configFile))
        assertFalse(Files.exists(configFile.resolveSibling("config.yml.bak")))
    }

    @Test
    fun readsCustomUsernameRule(@TempDir directory: Path) {
        val configFile = directory.resolve("config.yml")
        Files.writeString(
            configFile,
            """
            locale: en
            messages:
              format: MINI_MESSAGE
            database:
              type: SQLITE
              file: auth.db
            validation:
              username-pattern: '^player_[0-9]+$'
            """.trimIndent(),
        )

        val config = loadConfig(configFile)

        assertEquals("en", config.locale)
        assertEquals(MessageFormat.MINI_MESSAGE, config.messageFormat)
        assertTrue(config.security.isUsernameValid("player_42"))
        assertFalse(config.security.isUsernameValid("Player_42"))
    }

    @Test
    fun rejectsUnsupportedLocale(@TempDir directory: Path) {
        val configFile = directory.resolve("config.yml")
        Files.writeString(configFile, "locale: de\n")

        val error = assertThrows(IOException::class.java) {
            loadConfig(configFile)
        }

        assertTrue(error.message?.contains("Supported locales: ru, en") == true)
    }

    @Test
    fun allowsDisablingAuthenticationReminders(@TempDir directory: Path) {
        val configFile = directory.resolve("config.yml")
        Files.writeString(configFile, "features:\n  session:\n    reminder-seconds: 0\n")

        val config = loadConfig(configFile)

        assertTrue(config.features.reminderInterval.isZero)
    }

    @Test
    fun buildsDriverSpecificTlsDatabaseUrls(@TempDir directory: Path) {
        val configFile = directory.resolve("config.yml")
        Files.writeString(
            configFile,
            """
            database:
              type: MYSQL
              mysql:
                host: db.example.test
                port: 3306
                database: pnauth
                use-ssl: true
                server-timezone: UTC
            """.trimIndent(),
        )
        assertTrue(loadConfig(configFile).storage.url.contains("sslMode=VERIFY_IDENTITY"))

        Files.writeString(
            configFile,
            """
            database:
              type: POSTGRESQL
              postgresql:
                host: db.example.test
                port: 5432
                database: pnauth
                use-ssl: true
            """.trimIndent(),
        )
        val postgresUrl = loadConfig(configFile).storage.url
        assertTrue(postgresUrl.contains("sslmode=verify-full"))
        assertFalse(postgresUrl.contains("serverTimezone"))
    }

    @Test
    fun migratesLegacyForkedPicoLimboDownload(@TempDir directory: Path) {
        val configFile = directory.resolve("config.yml")
        Files.writeString(
            configFile,
            """
            limbo:
              download-base-url: "https://github.com/pnFolder/PicoLimbo/releases/download/v1.13.2-pn.2%2Bmc26.2/"
              download-sha-256: "701ad39c987e01edc659198d166e91d91a3182b8ae7df3bcc7c8366629089e13"
            """.trimIndent(),
        )

        val config = loadConfig(configFile)

        assertEquals(LimboSettings.OFFICIAL_DOWNLOAD_BASE_URL, config.limbo.downloadBaseUrl)
        assertEquals(LimboSettings.OFFICIAL_DOWNLOAD_SHA256, config.limbo.downloadSha256)
        val persisted = Files.readString(configFile)
        assertTrue(persisted.contains("github.com/pnFolder/PicoLimbo"))
        assertFalse(persisted.contains("github.com/Quozul/PicoLimbo"))
    }
}
