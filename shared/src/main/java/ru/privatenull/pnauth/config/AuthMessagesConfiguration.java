package ru.privatenull.pnauth.config;

import org.pnfolder.pnlibrary.api.config.CommentPolicy;
import org.pnfolder.pnlibrary.api.config.ConfigNamingStrategy;
import org.pnfolder.pnlibrary.api.config.ConfigOptions;
import org.pnfolder.pnlibrary.api.config.ConfigScope;
import org.pnfolder.pnlibrary.api.config.ManagedConfig;
import org.pnfolder.pnlibrary.api.config.MissingValuePolicy;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageFormat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

/**
 * Manages localized {@code messages_<locale>.yml} files using pnLibrary's {@link ConfigScope}.
 *
 * <p>Registered documents are tracked per {@link ConfigScope} so configuration reloads reuse the existing
 * {@link ManagedConfig} registration safely via {@link ManagedConfig#reloadValue()}.
 */
public class AuthMessagesConfiguration {
    private static final Map<ConfigScope, Map<String, AuthMessagesConfiguration>> SCOPE_CACHE =
            Collections.synchronizedMap(new WeakHashMap<>());

    private final Path file;
    private final String locale;
    private final ManagedConfig<AuthMessagesYamlConfig> document;
    private volatile MessageFormat format;
    private volatile boolean loaded;

    public AuthMessagesConfiguration(ConfigScope scope, Path dataFolder, String locale, MessageFormat format) {
        this(scope, dataFolder, locale, format, null);
    }

    public AuthMessagesConfiguration(
            ConfigScope scope,
            Path dataFolder,
            String locale,
            MessageFormat format,
            PnLogger logger
    ) {
        Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(dataFolder, "dataFolder");
        this.locale = normalizeLocale(locale);
        this.format = format != null ? format : MessageFormat.MINI_MESSAGE;
        String relativePath = relativePath(this.locale);
        this.file = dataFolder.toAbsolutePath().normalize().resolve(relativePath);
        this.document = scope.yaml(
                relativePath,
                AuthMessagesYamlConfig.class,
                () -> AuthMessagesYamlConfig.forLocale(this.locale),
                ConfigOptions.builder()
                        .naming(ConfigNamingStrategy.KEBAB_CASE)
                        .missingValues(MissingValuePolicy.USE_DEFAULT)
                        .comments(CommentPolicy.PRESERVE)
                        .build(),
                yaml -> List.of()
        );
    }

    /**
     * Loads or reloads the message bundle for {@code locale} without registering duplicate paths in {@code scope}.
     */
    public static AuthMessages loadOrReload(
            ConfigScope scope,
            Path dataFolder,
            String locale,
            MessageFormat format,
            PnLogger logger
    ) throws IOException {
        Objects.requireNonNull(scope, "scope");
        String normalizedLocale = normalizeLocale(locale);
        String pathKey = relativePath(normalizedLocale);
        AuthMessagesConfiguration config;
        synchronized (SCOPE_CACHE) {
            Map<String, AuthMessagesConfiguration> byPath =
                    SCOPE_CACHE.computeIfAbsent(scope, ignored -> new HashMap<>());
            config = byPath.get(pathKey);
            if (config == null) {
                config = new AuthMessagesConfiguration(scope, dataFolder, normalizedLocale, format, logger);
                byPath.put(pathKey, config);
            }
        }
        return config.loaded ? config.reload(format) : config.load(format);
    }

    public ManagedConfig<AuthMessagesYamlConfig> document() {
        return document;
    }

    public Path file() {
        return file;
    }

    public AuthMessages load() throws IOException {
        return load(this.format);
    }

    public AuthMessages load(MessageFormat updatedFormat) throws IOException {
        if (updatedFormat != null) {
            this.format = updatedFormat;
        }
        AuthMessages messages = toMessages(document.loadValue());
        this.loaded = true;
        return messages;
    }

    public AuthMessages reload(MessageFormat updatedFormat) throws IOException {
        if (updatedFormat != null) {
            this.format = updatedFormat;
        }
        AuthMessages messages = toMessages(document.reloadValue());
        this.loaded = true;
        return messages;
    }

    private AuthMessages toMessages(AuthMessagesYamlConfig yaml) {
        return yaml.toAuthMessages(format);
    }

    private static String relativePath(String normalizedLocale) {
        return "messages/messages_" + normalizedLocale + ".yml";
    }

    private static String normalizeLocale(String locale) {
        String value = locale == null ? "ru" : locale.trim().toLowerCase(Locale.ROOT);
        return ("ru".equals(value) || "en".equals(value)) ? value : "ru";
    }
}
