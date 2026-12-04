package ru.privatenull.pnauth.config;

import org.junit.jupiter.api.AfterEach;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.config.ManagedConfigFile;
import org.pnfolder.pnlibrary.config.YamlConfigurations;
import org.pnfolder.pnlibrary.spi.platform.plugin.PlatformOwnership;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class ConfigTestSupport {
    protected final List<ManagedConfigFile> registrations = new ArrayList<>();
    private final List<YamlConfigurations> services = new ArrayList<>();

    protected PnAuthConfiguration configuration(Path file) {
        return configuration(file, null, ignored -> {
        });
    }

    protected PnAuthConfiguration configuration(Path file, PnLogger logger) {
        return configuration(file, logger, ignored -> {
        });
    }

    protected PnAuthConfiguration configuration(Path file, Consumer<AuthConfig> validate) {
        return configuration(file, null, validate);
    }

    protected PnAuthConfiguration configuration(Path file, boolean paper) {
        return configuration(file, null, ignored -> {
        }, paper);
    }

    protected PnAuthConfiguration configuration(Path file, PnLogger logger, Consumer<AuthConfig> validate) {
        return configuration(file, logger, validate, false);
    }

    protected PnAuthConfiguration configuration(Path file, PnLogger logger, Consumer<AuthConfig> validate, boolean paper) {
        YamlConfigurations service = new YamlConfigurations(new PlatformOwnership() {
            @Override
            public Path ownerDataFolder(Object owner) {
                return file.getParent();
            }

            @Override
            public Map<String, String> ownerDetails(Object owner) {
                return Map.of("id", "pnauth-test");
            }
        });
        service.setFileListener(managedFile -> {
            registrations.add(managedFile);
            return () -> registrations.remove(managedFile);
        });
        services.add(service);
        return new PnAuthConfiguration(service.scope(this), file, validate, logger, paper);
    }

    protected AuthConfig loadConfig(Path file) throws IOException {
        return configuration(file).load();
    }

    @AfterEach
    protected void closeConfigurations() {
        for (int i = services.size() - 1; i >= 0; i--) {
            services.get(i).close();
        }
    }
}
