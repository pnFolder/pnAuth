package ru.privatenull.pnauth.config;

import ru.privatenull.pnauth.config.files.*;
import ru.privatenull.pnauth.config.layout.*;
import ru.privatenull.pnauth.config.texts.MessageLayout;
import ru.privatenull.pnauth.config.texts.MessageSerializer;
import ru.privatenull.pnauth.config.texts.Texts;
import ru.privatenull.pnauth.verification.bot.BotButtons;
import ru.privatenull.pnauth.verification.bot.BotTexts;
import ru.privatenull.pnauth.verification.bot.BotTextsFile;

import java.util.LinkedHashMap;
import java.io.UncheckedIOException;
import ru.privatenull.pnauth.message.Message;
import org.pnfolder.pnlibrary.api.config.CommentPolicy;
import org.pnfolder.pnlibrary.api.config.ConfigDocument;
import org.pnfolder.pnlibrary.api.config.ConfigNamingStrategy;
import org.pnfolder.pnlibrary.api.config.ConfigOptions;
import org.pnfolder.pnlibrary.api.config.ConfigProblem;
import org.pnfolder.pnlibrary.api.config.ConfigScope;
import org.pnfolder.pnlibrary.api.config.ManagedConfig;
import org.pnfolder.pnlibrary.api.config.MissingValuePolicy;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.message.MessageFormat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.Map;
import java.util.function.Consumer;
import ru.privatenull.pnauth.config.yaml.SafeYaml;

/**
 * Регистрирует файлы настроек pnAuth ({@link ConfigLayout#FILES}) в области конфигов модуля. В каждом файле
 * настройки одной функции и её тексты ({@code messages}).
 *
 * <p>Каждый файл проверяется вместе с текущими значениями остальных: если правка одного файла ломает
 * настройки, pnLibrary оставляет прошлое рабочее значение этого файла.
 */
public class PnAuthConfiguration {
    /** Один файл: тип, значения по умолчанию и куда он кладётся в общую сборку. */
    private static final class Part<T> {
        private final String path;
        private final Class<T> type;
        private final Supplier<T> defaults;
        private final BiConsumer<PnAuthYamlConfig, T> put;
        private ManagedConfig<T> document;

        private Part(String path, Class<T> type, Supplier<T> defaults, BiConsumer<PnAuthYamlConfig, T> put) {
            this.path = path;
            this.type = type;
            this.defaults = defaults;
            this.put = put;
        }

        private T current() {
            return document != null && document.isLoaded() ? document.getValue() : defaults.get();
        }

        @SuppressWarnings("unchecked")
        private void apply(PnAuthYamlConfig target, Object value) {
            put.accept(target, (T) value);
        }
    }

    private final Path file;
    private final Path folder;
    private final Consumer<AuthConfig> validate;
    private final String fallbackJdbcUrl;
    private final PnLogger logger;
    private final Part<ConfigYml> main;
    private final List<Part<?>> parts = new ArrayList<>();
    /** Язык из config.yml: на нём создаются тексты. Читается до загрузки файлов. */
    private volatile String locale = "ru";

    public PnAuthConfiguration(ConfigScope scope, Path file) {
        this(scope, file, config -> {
        }, null, false);
    }

    public PnAuthConfiguration(ConfigScope scope, Path file, Consumer<AuthConfig> validate) {
        this(scope, file, validate, null, false);
    }

    public PnAuthConfiguration(ConfigScope scope, Path file, PnLogger logger) {
        this(scope, file, config -> {
        }, logger, false);
    }

    public PnAuthConfiguration(ConfigScope scope, Path file, Consumer<AuthConfig> validate, PnLogger logger) {
        this(scope, file, validate, logger, false);
    }

    /**
     * @param paper {@code true} на Paper/Folia: тогда создаётся и {@code paper.yml}
     */
    public PnAuthConfiguration(ConfigScope scope, Path file, Consumer<AuthConfig> validate,
                               PnLogger logger, boolean paper) {
        this.file = file;
        this.folder = file.toAbsolutePath().normalize().getParent();
        this.validate = validate != null ? validate : config -> {
        };
        this.logger = logger;
        this.fallbackJdbcUrl = "jdbc:sqlite:" + folder.resolve("auth.db");
        scope.serializer(Message.class, new MessageSerializer());
        scope.serializer(
            MessageFormat.class,
            new MessageFormatSerializer(logger != null ? logger.with("component", "config") : null)
        );
        main = new Part<>(ConfigLayout.MAIN, ConfigYml.class, () -> ConfigYml.of(locale), (y, v) -> {
            y.main.LOCALE = v.LOCALE;
            y.main.TEXT_FORMAT = v.TEXT_FORMAT;
            y.main.FORMATS = v.FORMATS;
            y.database = v.DATABASE;
            y.network = v.NETWORK;
            y.servers = v.SERVERS;
            y.limbo = v.LIMBO;
            y.commands.AUTH = v.COMMANDS.AUTH;
            y.commands.STATUS = v.COMMANDS.STATUS;
            y.commands.SHORTCUTS = v.SHORTCUTS;
            texts(y, ConfigLayout.MAIN, v.MESSAGES);
        });
        parts.add(main);
        add(ConfigLayout.PASSWORD, PasswordYml.class, () -> PasswordYml.of(locale), (y, v) -> {
            y.main.LOGIN = v.LOGIN;
            y.main.BEFORE_LOGIN = v.BEFORE_LOGIN;
            y.commands.REGISTER = v.COMMANDS.REGISTER;
            y.commands.LOGIN = v.COMMANDS.LOGIN;
            y.commands.CHANGEPASSWORD = v.COMMANDS.CHANGEPASSWORD;
            y.commands.LOGOUT = v.COMMANDS.LOGOUT;
            y.commands.UNREGISTER = v.COMMANDS.UNREGISTER;
            texts(y, ConfigLayout.PASSWORD, v.MESSAGES);
        });
        add(ConfigLayout.SESSION, SessionYml.class, () -> SessionYml.of(locale), (y, v) -> {
            y.methods.SESSION = v.SESSION;
            texts(y, ConfigLayout.SESSION, v.MESSAGES);
        });
        add(ConfigLayout.PREMIUM, PremiumYml.class, () -> PremiumYml.of(locale), (y, v) -> {
            y.methods.PREMIUM = v.PREMIUM;
            y.commands.PREMIUM = v.COMMANDS.PREMIUM;
            texts(y, ConfigLayout.PREMIUM, v.MESSAGES);
        });
        add(ConfigLayout.TOTP, TwoFactorYml.class, () -> TwoFactorYml.of(locale), (y, v) -> {
            y.methods.TOTP = v.TOTP;
            y.commands.TOTP = v.COMMANDS.TOTP;
            texts(y, ConfigLayout.TOTP, v.MESSAGES);
        });
        add(ConfigLayout.SCREEN, ScreenYml.class, () -> ScreenYml.of(locale), (y, v) -> {
            y.main.INTERFACE = v.INTERFACE;
            y.figures = v.FIGURES;
            texts(y, ConfigLayout.SCREEN, v.MESSAGES);
        });
        add(ConfigLayout.MESSENGERS, MessengersCommonYml.class, () -> MessengersCommonYml.of(locale), (y, v) -> {
            y.messengers.LINK = v.LINK;
            y.messengers.PROTECTION = v.PROTECTION;
            y.messengers.FLOOD = v.FLOOD;
            y.commands.LINK = v.COMMANDS.LINK;
            texts(y, ConfigLayout.MESSENGERS, v.MESSAGES);
        });
        add(ConfigLayout.TELEGRAM, TelegramYml.class, () -> TelegramYml.of(locale), (y, v) -> {
            y.messengers.TELEGRAM = v.BOT;
            y.messengers.TELEGRAM_WIDGET = v.TELEGRAM_WIDGET;
            y.messengers.TELEGRAM_RICH = v.TELEGRAM_RICH;
            y.messengers.TELEGRAM_MINI_APP = v.TELEGRAM_MINI_APP;
            y.messengers.BANNERS = v.BANNERS;
            y.telegramTexts = botTexts(v.MESSAGES, v.BUTTONS);
        });
        add(ConfigLayout.VK, VkYml.class, () -> VkYml.of(locale), (y, v) -> {
            y.messengers.VK = v.BOT;
            y.vkTexts = botTexts(v.MESSAGES, v.BUTTONS);
        });
        add(ConfigLayout.DISCORD, DiscordYml.class, () -> DiscordYml.of(locale), (y, v) -> {
            y.messengers.DISCORD = v.BOT;
            y.discordTexts = botTexts(v.MESSAGES, v.BUTTONS);
        });
        add(ConfigLayout.PASSWORDS, PasswordsYml.class, () -> PasswordsYml.of(locale), (y, v) -> {
            y.security.PASSWORD = v.PASSWORD;
            y.security.ATTEMPTS = v.ATTEMPTS;
            y.security.HASHING = v.HASHING;
            texts(y, ConfigLayout.PASSWORDS, v.MESSAGES);
        });
        add(ConfigLayout.CAPTCHA, CaptchaYml.class, () -> CaptchaYml.of(locale), (y, v) -> {
            y.methods.CAPTCHA = v.CAPTCHA;
            texts(y, ConfigLayout.CAPTCHA, v.MESSAGES);
        });
        add(ConfigLayout.ACCOUNTS, AccountsYml.class, () -> AccountsYml.of(locale), (y, v) -> {
            y.security.REJOIN_DELAY = v.REJOIN_DELAY;
            y.security.NICKNAME = v.NICKNAME;
            y.security.ACCOUNTS_PER_IP = v.ACCOUNTS_PER_IP;
            texts(y, ConfigLayout.ACCOUNTS, v.MESSAGES);
        });
        add(ConfigLayout.ADMIN, AdminYml.class, () -> AdminYml.of(locale), (y, v) -> {
            y.main.LOGS = v.LOGS;
            texts(y, ConfigLayout.ADMIN, v.MESSAGES);
        });
        if (paper) {
            add(ConfigLayout.PAPER, PaperFile.class, PaperFile::new, (y, v) -> y.paper = v);
        }

        for (Part<?> part : parts) {
            register(scope, part);
        }
    }

    private static BotTextsFile botTexts(BotTexts messages, BotButtons buttons) {
        BotTextsFile file = new BotTextsFile();
        file.messages = messages;
        file.buttons = buttons;
        return file;
    }

    /** Тексты файла в общую таблицу, включая ключи, которых нет в классе (например, своя скорость экрана). */
    private void texts(PnAuthYamlConfig target, String path, Object messages) {
        MessageLayout.flatten("", Texts.valuesOf(messages), target.texts);
        Path source = folder.resolve(path);
        if (!Files.isRegularFile(source)) {
            return;
        }
        try {
            if (SafeYaml.create().load(Files.readString(source)) instanceof Map<?, ?> root
                && root.get("messages") instanceof Map<?, ?> own) {
                Map<String, Object> flat = new LinkedHashMap<>();
                MessageLayout.flatten("", own, flat);
                flat.forEach(target.texts::putIfAbsent);
            }
        } catch (IOException error) {
            throw new UncheckedIOException(path + ": " + error.getMessage(), error);
        }
    }

    private <T> void add(String path, Class<T> type, Supplier<T> defaults, BiConsumer<PnAuthYamlConfig, T> put) {
        parts.add(new Part<>(path, type, defaults, put));
    }

    private <T> void register(ConfigScope scope, Part<T> part) {
        ConfigOptions options = ConfigOptions.builder()
            .naming(ConfigNamingStrategy.KEBAB_CASE)
            .missingValues(MissingValuePolicy.ADD)
            .comments(CommentPolicy.ADD_MISSING)
            .build();
        part.document = scope.yaml(part.path, part.type, part.defaults, options, value -> {
            try {
                this.validate.accept(runtime(assemble(part, value)));
                return List.of();
            } catch (Exception error) {
                return List.of(new ConfigProblem(part.path, ConfigErrorNotice.cleanErrorMessage(error)));
            }
        });
    }

    /** Файл config.yml. */
    public ManagedConfig<ConfigYml> document() {
        return main.document;
    }

    public ManagedConfig<ConfigYml> getDocument() {
        return main.document;
    }

    /** Все файлы по порядку {@link ConfigLayout#FILES}. */
    public List<ManagedConfig<?>> documents() {
        return parts.stream().<ManagedConfig<?>>map(part -> part.document).toList();
    }

    public AuthConfig load() throws IOException {
        HubConfigSync.pull(folder, logger);
        locale = readLocale();
        return read(ManagedConfig::loadValue);
    }

    public AuthConfig reload() throws IOException {
        HubConfigSync.pull(folder, logger);
        locale = readLocale();
        return read(ManagedConfig::reloadValue);
    }

    private String readLocale() {
        try {
            if (Files.isRegularFile(file)) {
                Object parsed = SafeYaml.create().load(Files.readString(file));
                if (parsed instanceof Map<?, ?> map && map.get("locale") != null) {
                    return "en".equalsIgnoreCase(String.valueOf(map.get("locale")).trim()) ? "en" : "ru";
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // Сломанный config.yml покажет обычная загрузка.
        }
        return "ru";
    }

    /** Общая сборка, где один файл заменён проверяемым значением. */
    private PnAuthYamlConfig assemble(Part<?> replaced, Object value) {
        PnAuthYamlConfig yaml = new PnAuthYamlConfig();
        for (Part<?> part : parts) {
            part.apply(yaml, part == replaced ? value : part.current());
        }
        return yaml;
    }

    private AuthConfig runtime(PnAuthYamlConfig yaml) throws IOException {
        return AuthConfig.fromYaml(yaml, file, fallbackJdbcUrl);
    }

    private AuthConfig read(Function<ManagedConfig<?>, ?> load) throws IOException {
        // Сначала остальные файлы, потом config.yml. Ошибка в одном файле не мешает перечитать остальные.
        RuntimeException first = null;
        List<Part<?>> order = new ArrayList<>(parts.subList(1, parts.size()));
        order.add(main);
        for (Part<?> part : order) {
            try {
                load.apply(part.document);
            } catch (RuntimeException error) {
                if (first == null) {
                    first = error;
                }
            }
        }
        if (first != null) {
            throw new IOException(ConfigErrorNotice.cleanErrorMessage(first), first);
        }
        try {
            return runtime(assemble(null, null));
        } catch (RuntimeException error) {
            throw new IOException(ConfigErrorNotice.cleanErrorMessage(error), error);
        }
    }
}
