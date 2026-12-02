package ru.privatenull.pnauth.routing;

import org.junit.jupiter.api.Test;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.network.NetworkServer;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerBalancerTest {

    @Test
    void leastPlayersBalancerSelectsLowestCount() {
        NetworkProxy proxy = fakeProxy(
            Map.of(
                "hub-1", 50,
                "hub-2", 10,
                "hub-3", 80
            )
        );
        ServerBalancer balancer = ServerBalancerFactory.create(ServerBalancerMode.LEAST_PLAYERS);
        Optional<String> selected = balancer.selectServer(List.of("hub-1", "hub-2", "hub-3"), proxy);

        assertTrue(selected.isPresent());
        assertEquals("hub-2", selected.get());
    }

    @Test
    void lowestLoadPercentSelectsServerWithLowestRatio() {
        // hub-small has 40/50 players (80% load)
        // hub-large has 100/250 players (40% load) -> should be selected!
        NetworkProxy proxy = fakeProxy(
            Map.of(
                "hub-small", 40,
                "hub-large", 100
            )
        );
        Map<String, Integer> limits = Map.of("hub-small", 50, "hub-large", 250);
        ServerBalancer balancer = ServerBalancerFactory.create(
            ServerBalancerMode.LOWEST_LOAD_PERCENT,
            100,
            limits
        );
        Optional<String> selected = balancer.selectServer(List.of("hub-small", "hub-large"), proxy);

        assertTrue(selected.isPresent());
        assertEquals("hub-large", selected.get());
    }

    @Test
    void firstAvailableBalancerSelectsFirstExisting() {
        NetworkProxy proxy = fakeProxy(Map.of("hub-2", 5));
        ServerBalancer balancer = ServerBalancerFactory.create(ServerBalancerMode.FIRST_AVAILABLE);
        Optional<String> selected = balancer.selectServer(List.of("offline-1", "hub-2", "hub-3"), proxy);

        assertTrue(selected.isPresent());
        assertEquals("hub-2", selected.get());
    }

    @Test
    void fillingBalancerFillsUntilMaxPlayersReached() {
        NetworkProxy proxy = fakeProxy(
            Map.of(
                "hub-1", 100,
                "hub-2", 40,
                "hub-3", 0
            )
        );
        ServerBalancer balancer = ServerBalancerFactory.create(ServerBalancerMode.FILLING, 100);
        Optional<String> selected = balancer.selectServer(List.of("hub-1", "hub-2", "hub-3"), proxy);

        assertTrue(selected.isPresent());
        assertEquals("hub-2", selected.get());
    }

    private NetworkProxy fakeProxy(Map<String, Integer> servers) {
        return (NetworkProxy) Proxy.newProxyInstance(
            NetworkProxy.class.getClassLoader(),
            new Class<?>[]{NetworkProxy.class},
            (proxy, method, args) -> {
                if ("server".equals(method.getName())) {
                    String name = (String) args[0];
                    Integer count = servers.get(name);
                    if (count == null) {
                        return null;
                    }
                    return Proxy.newProxyInstance(
                        NetworkServer.class.getClassLoader(),
                        new Class<?>[]{NetworkServer.class},
                        (serverProxy, serverMethod, serverArgs) -> switch (serverMethod.getName()) {
                            case "getOnlinePlayers" -> count;
                            case "getName" -> name;
                            default -> null;
                        }
                    );
                }
                return null;
            }
        );
    }
}
