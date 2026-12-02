package ru.privatenull.pnauth.limbo;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class LimboServerRegistry {
    private final Map<String, LimboServerProvider> providers = new LinkedHashMap<>();

    public void register(LimboServerProvider provider) {
        if (provider.id() == null || provider.id().isBlank()) {
            throw new IllegalArgumentException("Invalid limbo provider");
        }
        String key = provider.id().toLowerCase(Locale.ROOT);
        if (providers.containsKey(key)) {
            throw new IllegalArgumentException("Limbo provider is already registered: " + provider.id());
        }
        providers.put(key, provider);
    }

    public LimboServer create(String providerId, LimboServerContext context) {
        LimboServerProvider provider = providers.get(providerId.toLowerCase(Locale.ROOT));
        if (provider == null) {
            throw new IllegalArgumentException("Unknown limbo provider: " + providerId);
        }
        return provider.create(context);
    }
}
