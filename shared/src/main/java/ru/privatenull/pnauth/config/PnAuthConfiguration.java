package ru.privatenull.pnauth.config;

import org.pnfolder.pnlibrary.api.config.CommentPolicy;
import org.pnfolder.pnlibrary.api.config.ConfigNamingStrategy;
import org.pnfolder.pnlibrary.api.config.ConfigOptions;
import org.pnfolder.pnlibrary.api.config.ConfigProblem;
import org.pnfolder.pnlibrary.api.config.ConfigScope;
import org.pnfolder.pnlibrary.api.config.ManagedConfig;
import org.pnfolder.pnlibrary.api.config.MissingValuePolicy;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.message.MessageFormat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Registers config.yml once in pnAuth's existing module scope. */
public class PnAuthConfiguration {
    private final Path file;
    private final Consumer<AuthConfig> validate;
    private final String fallbackJdbcUrl;
    private final ManagedConfig<PnAuthYamlConfig> document;

    public PnAuthConfiguration(ConfigScope scope, Path file) {
        this(scope, file, config -> {
        }, null);
    }

    public PnAuthConfiguration(ConfigScope scope, Path file, Consumer<AuthConfig> validate) {
        this(scope, file, validate, null);
    }

    public PnAuthConfiguration(ConfigScope scope, Path file, PnLogger logger) {
        this(scope, file, config -> {
        }, logger);
    }

    public PnAuthConfiguration(ConfigScope scope, Path file, Consumer<AuthConfig> validate, PnLogger logger) {
        this.file = file;
        this.validate = validate != null ? validate : config -> {
        };
        this.fallbackJdbcUrl = "jdbc:sqlite:" + file.toAbsolutePath().normalize().getParent().resolve("auth.db");
        scope.serializer(
            MessageFormat.class,
            new MessageFormatSerializer(logger != null ? logger.with("component", "config") : null)
        );
        this.document = scope.yaml(
            "config.yml",
            PnAuthYamlConfig.class,
            PnAuthYamlConfig::new,
            ConfigOptions.builder()
                .naming(ConfigNamingStrategy.KEBAB_CASE)
                .missingValues(MissingValuePolicy.USE_DEFAULT)
                .comments(CommentPolicy.PRESERVE)
                .migrations(new AuthConfigSteps())
                .build(),
            yaml -> {
                try {
                    this.validate.accept(runtime(yaml));
                    return List.of();
                } catch (Exception error) {
                    String message = error.getMessage();
                    return List.of(new ConfigProblem("config.yml", message != null ? message : "Invalid configuration"));
                }
            }
        );
    }

    public ManagedConfig<PnAuthYamlConfig> document() {
        return document;
    }

    public ManagedConfig<PnAuthYamlConfig> getDocument() {
        return document;
    }

    public AuthConfig load() throws IOException {
        return read(document::loadValue);
    }

    public AuthConfig reload() throws IOException {
        return read(document::reloadValue);
    }

    private AuthConfig runtime(PnAuthYamlConfig yaml) throws IOException {
        AuthConfigSteps.prepareRuntime(yaml);
        return AuthConfig.fromYaml(yaml, file, fallbackJdbcUrl);
    }

    private AuthConfig read(Supplier<PnAuthYamlConfig> load) throws IOException {
        try {
            return runtime(load.get());
        } catch (RuntimeException error) {
            throw new IOException("Invalid pnAuth configuration at " + file + ": " + error.getMessage(), error);
        }
    }
}
