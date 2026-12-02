package ru.privatenull.pnauth.config;

import org.pnfolder.pnlibrary.api.config.CommentPolicy;
import org.pnfolder.pnlibrary.api.config.ConfigNamingStrategy;
import org.pnfolder.pnlibrary.api.config.ConfigOptions;
import org.pnfolder.pnlibrary.api.config.ConfigScope;
import org.pnfolder.pnlibrary.api.config.ManagedConfig;
import org.pnfolder.pnlibrary.api.config.MissingValuePolicy;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/** Shared factory registering standard pnAuth-style YAML configurations inside a {@link ConfigScope}. */
public final class AddonConfigs {
    private AddonConfigs() {
    }

    public static <T> ManagedConfig<T> registerYaml(
            ConfigScope scope,
            String relativePath,
            Class<T> type,
            Supplier<T> defaults
    ) {
        Objects.requireNonNull(scope, "ConfigScope is unavailable in the current environment");
        Objects.requireNonNull(relativePath, "relativePath");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(defaults, "defaults");
        return scope.yaml(
                relativePath,
                type,
                defaults,
                ConfigOptions.builder()
                        .naming(ConfigNamingStrategy.KEBAB_CASE)
                        .missingValues(MissingValuePolicy.USE_DEFAULT)
                        .comments(CommentPolicy.PRESERVE)
                        .build(),
                ignored -> List.of()
        );
    }
}
