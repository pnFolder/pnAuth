package ru.privatenull.pnauth.config;

import ru.privatenull.pnauth.config.texts.AdminTexts;
import ru.privatenull.pnauth.config.texts.CaptchaTexts;
import ru.privatenull.pnauth.config.texts.CommandTexts;
import ru.privatenull.pnauth.config.legacy.ConfigRelayout;
import ru.privatenull.pnauth.config.legacy.LegacyConfigSplit;
import ru.privatenull.pnauth.config.legacy.LegacyMessagesSplit;
import ru.privatenull.pnauth.config.texts.LoginTexts;
import ru.privatenull.pnauth.config.texts.MessageLayout;
import ru.privatenull.pnauth.config.texts.MessageSerializer;
import ru.privatenull.pnauth.config.texts.MessengerTexts;
import ru.privatenull.pnauth.config.texts.SecurityTexts;
import ru.privatenull.pnauth.config.texts.SessionTexts;
import ru.privatenull.pnauth.config.texts.Texts;
import ru.privatenull.pnauth.config.texts.TwoFactorTexts;
import java.util.LinkedHashMap;
import java.io.UncheckedIOException;
import ru.privatenull.pnauth.message.Message;
import ru.privatenull.pnauth.config.files.FiguresFile;
import org.pnfolder.pnlibrary.api.config.CommentPolicy;
import org.pnfolder.pnlibrary.api.config.ConfigDocument;
import org.pnfolder.pnlibrary.api.config.ConfigNamingStrategy;
import org.pnfolder.pnlibrary.api.config.ConfigOptions;
import org.pnfolder.pnlibrary.api.config.ConfigProblem;
import org.pnfolder.pnlibrary.api.config.ConfigScope;
import org.pnfolder.pnlibrary.api.config.ManagedConfig;
import org.pnfolder.pnlibrary.api.config.MissingValuePolicy;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.config.files.CommandsFile;
import ru.privatenull.pnauth.config.files.DatabaseFile;
import ru.privatenull.pnauth.config.files.LimboFile;
import ru.privatenull.pnauth.config.files.LoginMethodsFile;
import ru.privatenull.pnauth.config.files.MainFile;
import ru.privatenull.pnauth.config.files.MessengersFile;
import ru.privatenull.pnauth.config.files.NetworkFile;
import ru.privatenull.pnauth.config.files.PaperFile;
import ru.privatenull.pnauth.config.files.SecurityFile;
import ru.privatenull.pnauth.config.files.ServersFile;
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
import java.util.stream.Stream;
import ru.privatenull.pnauth.config.yaml.SafeYaml;

/**
 * Регистрирует файлы настроек pnAuth ({@link ConfigLayout#FILES}) и текстов ({@link MessageLayout#FILES}) в области
 * конфигов модуля. Старые раскладки (единый config.yml 1.3.3 и папки security/, methods/ и т.д.) переносятся
 * при загрузке сами, старые файлы складываются в {@link ConfigRelayout#OLD_FOLDER}.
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
    private final Part<MainFile> main;
    private final List<Part<?>> parts = new ArrayList<>();
    /** Файлы, которые только что записал перенос: их копии before-sync после первой загрузки не нужны. */
    private volatile List<String> relaidOut = List.of();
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
        relayout();

        main = new Part<>(ConfigLayout.MAIN, MainFile.class, MainFile::new, (y, v) -> y.main = v);
        parts.add(main);
        add(ConfigLayout.DATABASE, DatabaseFile.class, DatabaseFile::new, (y, v) -> y.database = v);
        add(ConfigLayout.SERVERS, ServersFile.class, ServersFile::new, (y, v) -> y.servers = v);
        add(ConfigLayout.COMMANDS, CommandsFile.class, CommandsFile::new, (y, v) -> y.commands = v);
        add(ConfigLayout.SECURITY, SecurityFile.class, SecurityFile::new, (y, v) -> y.security = v);
        add(ConfigLayout.METHODS, LoginMethodsFile.class, LoginMethodsFile::new, (y, v) -> y.methods = v);
        add(ConfigLayout.MESSENGERS, MessengersFile.class, MessengersFile::new, (y, v) -> y.messengers = v);
        add(ConfigLayout.NETWORK, NetworkFile.class, NetworkFile::new, (y, v) -> y.network = v);
        add(ConfigLayout.LIMBO, LimboFile.class, LimboFile::new, (y, v) -> y.limbo = v);
        add(ConfigLayout.FIGURES, FiguresFile.class, FiguresFile::new, (y, v) -> y.figures = v);
        if (paper) {
            add(ConfigLayout.PAPER, PaperFile.class, PaperFile::new, (y, v) -> y.paper = v);
        }
        texts(MessageLayout.LOGIN, LoginTexts.class, LoginTexts::new, LoginTexts::english);
        texts(MessageLayout.SECURITY, SecurityTexts.class, SecurityTexts::new, SecurityTexts::english);
        texts(MessageLayout.TOTP, TwoFactorTexts.class, TwoFactorTexts::new, TwoFactorTexts::english);
        texts(MessageLayout.CAPTCHA, CaptchaTexts.class, CaptchaTexts::new, CaptchaTexts::english);
        texts(MessageLayout.SESSION, SessionTexts.class, SessionTexts::new, SessionTexts::english);
        texts(MessageLayout.MESSENGERS, MessengerTexts.class, MessengerTexts::new, MessengerTexts::english);
        texts(MessageLayout.FALLBACK, CommandTexts.class, CommandTexts::new, CommandTexts::english);
        texts(MessageLayout.ADMIN, AdminTexts.class, AdminTexts::new, AdminTexts::english);

        for (Part<?> part : parts) {
            register(scope, part);
        }
    }

    /** Файл текстов читается прямо в свой класс; при другом языке в полях сначала ставится английский. */
    private <T> void texts(String path, Class<T> type, Supplier<T> russian, Consumer<T> english) {
        add(path, type, () -> {
            T file = russian.get();
            if (!"ru".equals(locale)) {
                english.accept(file);
            }
            return file;
        }, (y, v) -> {
            MessageLayout.flatten("", Texts.valuesOf(v), y.texts);
            addOwnKeys(path, y.texts);
        });
    }

    /** Ключи, которых нет в классе (например, своя скорость экрана), тоже берутся из файла. */
    private void addOwnKeys(String path, Map<String, Object> target) {
        Path file = folder.resolve(path);
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            Map<String, Object> own = new LinkedHashMap<>();
            MessageLayout.flatten("", LegacyConfigSplit.read(file), own);
            own.forEach(target::putIfAbsent);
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
    public ManagedConfig<MainFile> document() {
        return main.document;
    }

    public ManagedConfig<MainFile> getDocument() {
        return main.document;
    }

    /** Все файлы по порядку: настройки из {@link ConfigLayout#FILES}, затем тексты из {@link MessageLayout#FILES}. */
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
        relayout();
        return read(ManagedConfig::reloadValue);
    }

    /** Старая раскладка → новая. Ошибка переноса не мешает загрузке: файлы просто создадутся заново. */
    private void relayout() {
        try {
            if (ConfigRelayout.oldLayout(folder)) {
                LegacyConfigSplit.run(file);
                LegacyConfigSplit.resetOldCaptcha(folder);
                LegacyConfigSplit.removeProcessingTitle(file.toAbsolutePath().normalize());
                LegacyConfigSplit.renameUiCommand(folder);
                LegacyConfigSplit.migrateNetwork(folder.resolve("network/proxy.yml"));
                LegacyMessagesSplit.run(folder, readLocale());
                List<String> written = ConfigRelayout.run(folder);
                relaidOut = written;
                if (logger != null) {
                    logger.info("Настройки переложены в новую раскладку: " + String.join(", ", written)
                        + ". Старые файлы — в папке " + ConfigRelayout.OLD_FOLDER + ".");
                }
            }
        } catch (IOException | RuntimeException error) {
            if (logger != null) {
                logger.warning("Не удалось перенести старые настройки: " + error.getMessage()
                    + ". Новые файлы создадутся со значениями по умолчанию, старые остались на месте.");
            }
        }
        locale = readLocale();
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
        writeTextHeaders();
        dropRelayoutBackups();
        try {
            return runtime(assemble(null, null));
        } catch (RuntimeException error) {
            throw new IOException(ConfigErrorNotice.cleanErrorMessage(error), error);
        }
    }

    /**
     * У {@link ConfigDocument} нет аннотаций, поэтому библиотека создаёт {@code texts/*.yml} без шапки.
     * Дописываем её сами, если файла ещё нет комментария в начале. Ошибка записи не мешает работе.
     */
    private void writeTextHeaders() {
        for (MessageLayout.TextFile text : MessageLayout.FILES) {
            Path path = folder.resolve(text.path());
            try {
                if (!Files.isRegularFile(path)) {
                    continue;
                }
                String content = Files.readString(path);
                if (content.startsWith("#")) {
                    continue;
                }
                Files.writeString(path, textHeader(text) + content);
            } catch (IOException | RuntimeException error) {
                if (logger != null) {
                    logger.debug("Не удалось дописать шапку в " + text.path() + ": " + error.getMessage());
                }
            }
        }
    }

    /**
     * pnLibrary кладёт {@code *.before-sync-*.bak}, когда дописывает настройки в уже существующий файл. После переноса
     * это копии файлов, которые pnAuth сам только что записал: настоящие старые файлы лежат в {@code old-config/}.
     * Такие копии удаляются, чтобы в папке не было лишнего.
     */
    private void dropRelayoutBackups() {
        List<String> written = relaidOut;
        relaidOut = List.of();
        for (String relative : written) {
            Path target = folder.resolve(relative);
            Path parent = target.getParent();
            if (parent == null || !Files.isDirectory(parent)) {
                continue;
            }
            String prefix = target.getFileName() + ".before-sync-";
            try (Stream<Path> siblings = Files.list(parent)) {
                for (Path backup : siblings.filter(path -> {
                    String name = path.getFileName().toString();
                    return name.startsWith(prefix) && name.endsWith(".bak");
                }).toList()) {
                    Files.deleteIfExists(backup);
                }
                ConfigRelayout.spaceHeader(folder, relative);
            } catch (IOException | RuntimeException error) {
                if (logger != null) {
                    logger.debug("Не удалось убрать копию " + relative + ": " + error.getMessage());
                }
            }
        }
    }

    public static String textHeader(MessageLayout.TextFile text) {
        return "# pnAuth: тексты — " + text.description() + ".\n"
            + "# Язык выбирается в config.yml → locale. Удалите ключ, и при следующем запуске вернётся текст по умолчанию.\n"
            + "# Тексты игроку можно писать списком действий: [message], [title] a | b, [actionbar], [sound] ключ, [ghast] вид.\n"
            + (MessageLayout.LOGIN.equals(text.path()) ? STEPS_GUIDE : "")
            + "\n";
    }

    /** Памятка в шапке texts/login.yml: как переделать вход этапами под себя. */
    private static final String STEPS_GUIDE = "#\n"
        + "# Вход этапами (раздел steps). Любую строку можно переписать как угодно, это обычный MiniMessage.\n"
        + "# steps.bar.text — боссбар. Пишите что хотите, подстановки по желанию:\n"
        + "#   {player} ник, {step} что сделать, {hint} как, {number} и {total} номер этапа и всего,\n"
        + "#   {clock} время 02:59 без оформления, {time} оно же из bar.parts, {steps} все этапы из bar.parts.\n"
        + "#   Например: text: '<gold>{player}</gold>, {step} <gray>({clock})</gray>'\n"
        + "# steps.bar.error — боссбар при ошибке: {error}, {advice}, {clock}, {time}, {player}.\n"
        + "# steps.card — строки в чате: {step}, {hint}, {error}, {advice}, {text} (строка времени).\n"
        + "# steps.screen — надпись по центру: {step}, {hint}; при ошибке {error}, {advice}.\n";
}
