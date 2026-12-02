package ru.privatenull.pnauth.routing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.pnfolder.pnlibrary.api.network.NetworkProxy
import java.lang.reflect.Proxy

class ServerBalancerTest {

    @Test
    fun leastPlayersBalancerSelectsLowestCount() {
        val proxy = FakeProxy(
            mapOf(
                "hub-1" to 50,
                "hub-2" to 10,
                "hub-3" to 80,
            ),
        )
        val balancer = ServerBalancerFactory.create(ServerBalancerMode.LEAST_PLAYERS)
        val selected = balancer.selectServer(listOf("hub-1", "hub-2", "hub-3"), proxy)

        assertTrue(selected.isPresent)
        assertEquals("hub-2", selected.get())
    }

    @Test
    fun lowestLoadPercentSelectsServerWithLowestRatio() {
        // hub-small has 40/50 players (80% load)
        // hub-large has 100/250 players (40% load) -> should be selected!
        val proxy = FakeProxy(
            mapOf(
                "hub-small" to 40,
                "hub-large" to 100,
            ),
        )
        val limits = mapOf("hub-small" to 50, "hub-large" to 250)
        val balancer = ServerBalancerFactory.create(
            ServerBalancerMode.LOWEST_LOAD_PERCENT,
            maxPlayersPerServer = 100,
            serverLimits = limits,
        )
        val selected = balancer.selectServer(listOf("hub-small", "hub-large"), proxy)

        assertTrue(selected.isPresent)
        assertEquals("hub-large", selected.get())
    }

    @Test
    fun firstAvailableBalancerSelectsFirstExisting() {
        val proxy = FakeProxy(mapOf("hub-2" to 5))
        val balancer = ServerBalancerFactory.create(ServerBalancerMode.FIRST_AVAILABLE)
        val selected = balancer.selectServer(listOf("offline-1", "hub-2", "hub-3"), proxy)

        assertTrue(selected.isPresent)
        assertEquals("hub-2", selected.get())
    }

    @Test
    fun fillingBalancerFillsUntilMaxPlayersReached() {
        val proxy = FakeProxy(
            mapOf(
                "hub-1" to 100,
                "hub-2" to 40,
                "hub-3" to 0,
            ),
        )
        val balancer = ServerBalancerFactory.create(ServerBalancerMode.FILLING, maxPlayersPerServer = 100)
        val selected = balancer.selectServer(listOf("hub-1", "hub-2", "hub-3"), proxy)

        assertTrue(selected.isPresent)
        assertEquals("hub-2", selected.get())
    }

    private fun FakeProxy(servers: Map<String, Int>): NetworkProxy = Proxy.newProxyInstance(
        NetworkProxy::class.java.classLoader,
        arrayOf(NetworkProxy::class.java),
    ) { _, method, args ->
        when (method.name) {
            "server" -> servers[args[0] as String]?.let { count ->
                Proxy.newProxyInstance(
                    org.pnfolder.pnlibrary.api.network.NetworkServer::class.java.classLoader,
                    arrayOf(org.pnfolder.pnlibrary.api.network.NetworkServer::class.java),
                ) { _, serverMethod, _ ->
                    when (serverMethod.name) {
                        "getOnlinePlayers" -> count
                        "getName" -> args[0]
                        else -> null
                    }
                }
            }

            else -> null
        }
    } as NetworkProxy
}
