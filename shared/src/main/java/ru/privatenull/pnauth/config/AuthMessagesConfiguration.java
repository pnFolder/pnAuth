package ru.privatenull.pnauth.config;

import org.pnfolder.pnlibrary.api.config.CommentPolicy;
import org.pnfolder.pnlibrary.api.config.ConfigNamingStrategy;
import org.pnfolder.pnlibrary.api.config.ConfigScope;
import org.pnfolder.pnlibrary.api.config.ManagedConfig;
import org.pnfolder.pnlibrary.api.config.MissingValuePolicy;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.api.config.ConfigOptions;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageFormat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Manages localized {@code messages_<locale>.yml} files using pnLibrary's {@link ConfigScope}.
 */
public class AuthMessagesConfiguration {
    private final Path file;
    private final String locale;
    private final ManagedConfig<AuthMessagesYamlConfig> document;
    private volatile MessageFormat format;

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
        String relativePath = "messages/messages_" + this.locale + ".yml";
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

    public ManagedConfig<AuthMessagesYamlConfig> document() {
        return document;
    }

    public Path file() {
        return file;
    }

    public AuthMessages load() throws IOException {
        return toMessages(document.loadValue());
    }

    public AuthMessages reload(MessageFormat updatedFormat) throws IOException {
        if (updatedFormat != null) {
            this.format = updatedFormat;
        }
        return toMessages(document.reloadValue());
    }

    private AuthMessages toMessages(AuthMessagesYamlConfig yaml) {
        return yaml.toAuthMessages(format);
    }

    private static String normalizeLocale(String locale) {
        String value = locale == null ? "ru" : locale.trim().toLowerCase(Locale.ROOT);
        return ("ru".equals(value) || "en".equals(value)) ? value : "ru";
    }
}
