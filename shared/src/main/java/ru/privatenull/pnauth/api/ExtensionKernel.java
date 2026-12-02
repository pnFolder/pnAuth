package ru.privatenull.pnauth.api;

import org.pnfolder.pnlibrary.api.config.ConfigScope;
import org.pnfolder.pnlibrary.api.config.ManagedConfig;
import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.services.ServiceManager;
import ru.privatenull.pnauth.config.AddonConfigs;
import ru.privatenull.pnauth.display.PlayerDisplay;
import ru.privatenull.pnauth.extension.AuthExtensionRegistry;
import ru.privatenull.pnauth.platform.AuthEnvironment;

import java.util.function.Supplier;

/** Generic extension surface. Consumers do not need to depend on authentication services. */
public interface ExtensionKernel {
    EventScope events();

    AuthExtensionRegistry extensions();

    PlayerDisplay display();

    AuthEnvironment platform();

    ServiceManager services();

    /** Returns the active pnLibrary {@link ConfigScope}, or {@code null} in standalone non-module environments. */
    default ConfigScope configs() {
        AuthEnvironment env = platform();
        return (env != null && env.module() != null) ? env.module().getConfigs() : null;
    }

    /** Registers a reloadable YAML configuration file using pnAuth's standard pnLibrary config conventions. */
    default <T> ManagedConfig<T> config(String relativePath, Class<T> type, Supplier<T> defaults) {
        return AddonConfigs.registerYaml(configs(), relativePath, type, defaults);
    }
}
