package ru.privatenull.pnauth.routing;

import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.network.NetworkServer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

/** Factory for creating multi-server routing balancers. */
public final class ServerBalancerFactory {
    private ServerBalancerFactory() {
    }

    public static ServerBalancer create(ServerBalancerMode mode) {
        return create(mode, 100, Map.of());
    }

    public static ServerBalancer create(ServerBalancerMode mode, int maxPlayersPerServer) {
        return create(mode, maxPlayersPerServer, Map.of());
    }

    public static ServerBalancer create(
        ServerBalancerMode mode,
        int maxPlayersPerServer,
        Map<String, Integer> serverLimits
    ) {
        Map<String, Integer> limits = serverLimits != null ? serverLimits : Map.of();
        return switch (mode) {
            case LEAST_PLAYERS -> new LeastPlayersBalancer();
            case LOWEST_LOAD_PERCENT -> new LowestLoadPercentBalancer(maxPlayersPerServer, limits);
            case FIRST_AVAILABLE -> new FirstAvailableBalancer();
            case ROUND_ROBIN -> new RoundRobinBalancer();
            case RANDOM -> new RandomBalancer();
            case FILLING -> new FillingBalancer(maxPlayersPerServer, limits);
        };
    }

    private static final class LeastPlayersBalancer implements ServerBalancer {
        @Override
        public Optional<String> selectServer(List<String> targets, NetworkProxy proxy) {
            if (targets.isEmpty()) {
                return Optional.empty();
            }
            if (proxy == null) {
                return Optional.of(targets.get(0));
            }

            String bestServer = null;
            int lowestCount = Integer.MAX_VALUE;

            for (String target : targets) {
                NetworkServer serverOpt = proxy.server(target);
                if (serverOpt != null) {
                    int count = serverOpt.getOnlinePlayers();
                    if (count < lowestCount) {
                        lowestCount = count;
                        bestServer = target;
                    }
                }
            }
            return Optional.ofNullable(bestServer != null ? bestServer : targets.get(0));
        }
    }

    private static final class LowestLoadPercentBalancer implements ServerBalancer {
        private final int defaultMax;
        private final Map<String, Integer> limits;

        private LowestLoadPercentBalancer(int defaultMax, Map<String, Integer> limits) {
            this.defaultMax = defaultMax;
            this.limits = limits;
        }

        @Override
        public Optional<String> selectServer(List<String> targets, NetworkProxy proxy) {
            if (targets.isEmpty()) {
                return Optional.empty();
            }
            if (proxy == null) {
                return Optional.of(targets.get(0));
            }

            String bestServer = null;
            double lowestRatio = Double.MAX_VALUE;

            for (String target : targets) {
                NetworkServer serverOpt = proxy.server(target);
                if (serverOpt != null) {
                    int count = serverOpt.getOnlinePlayers();
                    int maxCapacity = Math.max(1, limits.getOrDefault(target, defaultMax));
                    double ratio = (double) count / (double) maxCapacity;
                    if (ratio < lowestRatio) {
                        lowestRatio = ratio;
                        bestServer = target;
                    }
                }
            }
            return Optional.ofNullable(bestServer != null ? bestServer : targets.get(0));
        }
    }

    private static final class FirstAvailableBalancer implements ServerBalancer {
        @Override
        public Optional<String> selectServer(List<String> targets, NetworkProxy proxy) {
            if (targets.isEmpty()) {
                return Optional.empty();
            }
            if (proxy == null) {
                return Optional.of(targets.get(0));
            }

            for (String target : targets) {
                if (proxy.server(target) != null) {
                    return Optional.of(target);
                }
            }
            return Optional.ofNullable(targets.get(0));
        }
    }

    private static final class RoundRobinBalancer implements ServerBalancer {
        private final AtomicInteger index = new AtomicInteger(0);

        @Override
        public Optional<String> selectServer(List<String> targets, NetworkProxy proxy) {
            if (targets.isEmpty()) {
                return Optional.empty();
            }
            List<String> available = availableServers(targets, proxy);
            List<String> pool = !available.isEmpty() ? available : targets;
            int nextIndex = Math.abs(index.getAndIncrement() % pool.size());
            return Optional.of(pool.get(nextIndex));
        }
    }

    private static final class RandomBalancer implements ServerBalancer {
        @Override
        public Optional<String> selectServer(List<String> targets, NetworkProxy proxy) {
            if (targets.isEmpty()) {
                return Optional.empty();
            }
            List<String> available = availableServers(targets, proxy);
            List<String> pool = !available.isEmpty() ? available : targets;
            int randomIndex = ThreadLocalRandom.current().nextInt(pool.size());
            return Optional.of(pool.get(randomIndex));
        }
    }

    private static final class FillingBalancer implements ServerBalancer {
        private final int defaultMax;
        private final Map<String, Integer> limits;

        private FillingBalancer(int defaultMax, Map<String, Integer> limits) {
            this.defaultMax = defaultMax;
            this.limits = limits;
        }

        @Override
        public Optional<String> selectServer(List<String> targets, NetworkProxy proxy) {
            if (targets.isEmpty()) {
                return Optional.empty();
            }
            if (proxy == null) {
                return Optional.of(targets.get(0));
            }

            for (String target : targets) {
                NetworkServer serverOpt = proxy.server(target);
                if (serverOpt != null) {
                    int count = serverOpt.getOnlinePlayers();
                    int maxCapacity = limits.getOrDefault(target, defaultMax);
                    if (count < maxCapacity) {
                        return Optional.of(target);
                    }
                }
            }
            return Optional.ofNullable(targets.get(targets.size() - 1));
        }
    }

    private static List<String> availableServers(List<String> targets, NetworkProxy proxy) {
        if (proxy == null) {
            return targets;
        }
        List<String> available = new ArrayList<>();
        for (String target : targets) {
            if (proxy.server(target) != null) {
                available.add(target);
            }
        }
        return available;
    }
}
