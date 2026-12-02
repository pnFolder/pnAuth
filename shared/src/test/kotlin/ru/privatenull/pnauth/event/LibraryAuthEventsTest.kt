package ru.privatenull.pnauth.event

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import org.pnfolder.pnlibrary.api.events.listener.EventPriority
import org.pnfolder.pnlibrary.api.plugin.PluginId
import org.pnfolder.pnlibrary.core.events.EventDispatcher
import ru.privatenull.pnauth.api.AuthResult
import ru.privatenull.pnauth.config.settings.AuthSettings
import ru.privatenull.pnauth.service.AuthService
import ru.privatenull.pnauth.storage.AuthRecord
import ru.privatenull.pnauth.storage.AuthRepository
import java.lang.reflect.Proxy
import java.time.Duration
import java.util.Optional
import java.util.UUID

class LibraryAuthEventsTest {
    @Test
    fun publishesToTheRegisteredModuleScopeAndHonorsItsDenial() {
        val events = EventDispatcher { _, _, failure -> throw AssertionError(failure) }
        val scope = events.scope(PluginId.of("pnauth@auth"))
        var created = false
        val repository = Proxy.newProxyInstance(AuthRepository::class.java.classLoader, arrayOf(AuthRepository::class.java)) { _, method, _ ->
            when (method.name) {
                "findByUniqueId", "findByUsername" -> Optional.empty<AuthRecord>()

                "create" -> {
                    created = true
                    true
                }

                else -> null
            }
        } as AuthRepository
        val service = AuthService(repository, AuthSettings(4, 64, 3, Duration.ofMinutes(1), 10000), events = scope)
        val joined = ArrayList<String>()
        scope.subscribe(UserJoinedEvent::class.java) { joined.add(it.username()) }
        scope.subscribe(PreAuthOperationEvent::class.java, EventPriority.HIGHEST) { it.cancel("Blocked by library listener") }
        try {
            assertSame(scope, service.events())
            val player = UUID.randomUUID()
            service.onJoin(player, "Example").join()
            assertEquals(listOf("Example"), joined)
            assertEquals(AuthResult.OPERATION_DENIED, service.register(player, "Example", "password123", "password123").join())
            assertFalse(created)
        } finally {
            service.close()
            events.close()
        }
    }
}
