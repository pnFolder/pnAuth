package ru.privatenull.pnauth.platform;

import java.util.ArrayList;
import java.util.List;

/** Startup transfers ownership only after every service has initialized successfully. */
class StartupResources {
    private final List<AutoCloseable> resources = new ArrayList<>();

    <T extends AutoCloseable> T own(T resource) {
        resources.add(resource);
        return resource;
    }

    void forget(AutoCloseable resource) {
        resources.removeIf(item -> item == resource);
    }

    void commit() {
        resources.clear();
    }

    void rollback(Throwable failure) {
        for (int index = resources.size() - 1; index >= 0; index--) {
            AutoCloseable resource = resources.get(index);
            try {
                resource.close();
            } catch (Throwable closing) {
                if (closing != failure) {
                    failure.addSuppressed(closing);
                }
            }
        }
        resources.clear();
    }
}
