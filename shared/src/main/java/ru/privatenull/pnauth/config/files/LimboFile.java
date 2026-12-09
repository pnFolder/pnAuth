package ru.privatenull.pnauth.config.files;

import ru.privatenull.pnauth.config.FieldCompare;
import java.util.Set;
import java.util.Locale;
import java.net.URI;
import ru.privatenull.pnauth.config.settings.LimboForwarding;
import ru.privatenull.pnauth.config.SecretResolver;
import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ConfigSecret;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Файл {@code config.yml → limbo}: встроенный лёгкий сервер, где игрок ждёт входа. */
@ConfigComment({
    "pnAuth: встроенный Limbo — лёгкий сервер, где игрок вводит пароль.",
    "Чтобы игроки входили в нём, его server-name должен стоять в config.yml → servers.auth.",
    "Связано: имя сервера должно стоять в config.yml → servers.auth.",
    "Изменили файл — выполните /auth reload: встроенный Limbo перезапустится сам, прокси перезапускать не нужно.",
})
public class LimboFile {
    public static final String OFFICIAL_DOWNLOAD_BASE_URL =
        "https://github.com/Quozul/PicoLimbo/releases/download/v1.13.2%2Bmc26.2/";
    public static final String OFFICIAL_DOWNLOAD_SHA256 =
        "1ba19f3ba52179a5eb20336bded8efa5f7967fea198927d1de49ebf190f3a527";

    @ConfigComment({
        "Какой сервер запускать:",
        "pico      — PicoLimbo: от 5 МБ памяти, схематики .schem, Java не нужна;",
        "nanolimbo — NanoLimbo: около 100 МБ, пустой мир без схематик, отдельная Java;",
        "paper     — настоящий Paper: от 1 ГБ, плоский мир, нужен accept-eula.",
    })
    public String PROVIDER = "pico";

    @ConfigComment("Запускать Limbo вместе с pnAuth. Включён по умолчанию: без него игрокам нечем входить, пока вы сами не добавите реальный сервер в servers.auth.")
    public boolean ENABLED = true;

    @ConfigComment("Имя сервера на прокси. Добавьте его в config.yml → servers.auth.")
    public String SERVER_NAME = "auth";

    @ConfigComment("Адрес и порт Limbo. Порт 0 — pnAuth возьмёт свободный.")
    public String HOST = "127.0.0.1";

    @ConfigComment("Порт Limbo. 0 — pnAuth возьмёт свободный.")
    public int PORT = 25_566;

    @ConfigComment("Скачать PicoLimbo, если его нет. Адрес и контрольная сумма — только для своего зеркала.")
    public boolean AUTO_DOWNLOAD = true;

    @ConfigComment("Откуда качать PicoLimbo. Меняйте только на своё зеркало.")
    public String DOWNLOAD_BASE_URL = OFFICIAL_DOWNLOAD_BASE_URL;

    @ConfigComment("Контрольная сумма скачанного файла: с другой суммой он не запустится.")
    public String DOWNLOAD_SHA256 = OFFICIAL_DOWNLOAD_SHA256;

    @ConfigComment("Мир, в котором игрок ждёт входа. Изменения применяются после /auth reload (прокси перезапускать не нужно).")
    public World WORLD = new World();

    @ConfigComment("Передача данных игрока от прокси. Обычно менять не нужно.")
    public Forwarding FORWARDING = new Forwarding();

    @ConfigComment({
        "true — вы сами ведёте .data/limbo/pico_limbo.toml: секции world и forwarding выше не применяются.",
    })
    public boolean CUSTOM_TOML = false;

    @ConfigComment({
        "Только paper: что разрешено игрокам в лобби. По умолчанию — полная изоляция: ничего нельзя, никого не видно.",
        "Пример: чтобы включить чат и команду /rules, поставьте rules.chat: true и rules.commands: [rules].",
    })
    public Rules RULES = new Rules();

    @ConfigComment({
        "Только paper: папка с файлами для сервера лобби, путь относительно папки pnAuth, например lobby-files.",
        "При каждом запуске её содержимое копируется поверх папки сервера с тем же устройством: plugins/Свой.jar,",
        "plugins/Свой/config.yml, server.properties, свой мир. Так ставятся любые плагины и карты и их настройки.",
        "Пусто — ничего не копировать.",
    })
    public String OVERLAY = "";

    @ConfigComment("Только paper: версия 1.8.8, 1.12.2, 1.16.5 или latest.")
    public String VERSION = "latest";

    @ConfigComment("Только paper: вы принимаете EULA Minecraft (https://aka.ms/MinecraftEULA).")
    public boolean ACCEPT_EULA = true;

    @ConfigComment("Только paper: менять ли погоду.")
    public boolean WEATHER = false;

    @ConfigComment({
        "Только paper: докачать WorldEdit в plugins/ сервера, если задана схематика (world.schematic).",
        "Берётся с Modrinth под версию Paper, файл проверяется по SHA-512. false — положите WorldEdit сами.",
    })
    public boolean AUTO_WORLDEDIT = true;

    @ConfigComment({
        "nanolimbo и paper: откуда взять Java.",
        "automatic — pnAuth сам скачает подходящую (Eclipse Temurin); current — Java прокси; или путь к java.",
    })
    public String JAVA = "automatic";

    @ConfigComment("nanolimbo и paper: лимит памяти в МБ. 0 — 128 для nanolimbo, 1024 для paper.")
    public int MEMORY_MB = 0;

    @ConfigComment({
        "nanolimbo и paper: дополнительные флаги JVM.",
        "Пример:",
        "jvm-flags:",
        "  - -XX:+UseSerialGC",
        "  - -Xss512k",
        "Пусто: []",
    })
    public List<String> JVM_FLAGS = List.of();

    @ConfigComment({
        "Дополнительные встроенные серверы: ключ — имя сервера на прокси, значения — те же настройки, что выше.",
        "Только nanolimbo и paper (pico работает внутри прокси и один). У каждого свой порт и своя папка.",
        "Не забудьте добавить имя в config.yml → servers.auth. Вложенный extra внутри extra не читается.",
        "Пример:",
        "extra:",
        "  lobby2:",
        "    enabled: true",
        "    provider: paper",
        "    port: 25567",
        "Пусто: {}",
    })
    public Map<String, LimboFile> EXTRA = new LinkedHashMap<>();

    /** Основной сервер (если включён) и включённые дополнительные: имя на прокси → настройки. */
    public Map<String, LimboFile> enabledServers() {
        Map<String, LimboFile> result = new LinkedHashMap<>();
        if (ENABLED) {
            result.put(SERVER_NAME, this);
        }
        if (EXTRA != null) {
            EXTRA.forEach((name, extra) -> {
                if (extra != null && extra.ENABLED) {
                    result.put(name, extra);
                }
            });
        }
        return result;
    }

    /** Подставляет имя из ключа и пустые разделы, проверяет имена, порты и provider дополнительных серверов. */
    private void checkExtras() {
        if (EXTRA == null) {
            EXTRA = new LinkedHashMap<>();
        }
        Map<Integer, String> ports = new HashMap<>();
        Set<String> names = new HashSet<>();
        if (ENABLED) {
            names.add(SERVER_NAME.toLowerCase(Locale.ROOT));
            if (PORT != 0) {
                ports.put(PORT, SERVER_NAME);
            }
        }
        for (Map.Entry<String, LimboFile> entry : EXTRA.entrySet()) {
            String name = entry.getKey() == null ? "" : entry.getKey().trim();
            LimboFile extra = entry.getValue();
            if (name.isEmpty() || extra == null) {
                throw new IllegalArgumentException("limbo.extra: у сервера нужны имя и настройки");
            }
            extra.SERVER_NAME = name;
            extra.EXTRA = new LinkedHashMap<>();
            extra.WORLD = extra.WORLD == null ? new World() : extra.WORLD;
            extra.WORLD.SPAWN = extra.WORLD.SPAWN == null ? new Spawn() : extra.WORLD.SPAWN;
            extra.FORWARDING = extra.FORWARDING == null ? new Forwarding() : extra.FORWARDING;
            extra.RULES = extra.RULES == null ? new Rules() : extra.RULES;
            extra.check();
            if (!extra.ENABLED) {
                continue;
            }
            if ("pico".equalsIgnoreCase(extra.PROVIDER)) {
                throw new IllegalArgumentException("limbo.extra." + name
                    + ": pico работает внутри прокси и может быть только основным сервером; возьмите nanolimbo или paper");
            }
            if (!names.add(name.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("limbo.extra." + name + ": такое имя уже занято другим Limbo");
            }
            if (extra.PORT != 0 && ports.putIfAbsent(extra.PORT, name) != null) {
                throw new IllegalArgumentException("limbo.extra." + name + ": порт " + extra.PORT
                    + " уже занят Limbo '" + ports.get(extra.PORT) + "'");
            }
        }
    }

    /** Проверяет файл целиком: ошибка видна при загрузке, а не при запуске Limbo. */
    public void check() {
        if (PROVIDER == null || PROVIDER.isBlank()
            || SERVER_NAME == null || SERVER_NAME.isBlank()
            || HOST == null || HOST.isBlank()
            || PORT < 0 || PORT > 65_535
            || DOWNLOAD_BASE_URL == null || DOWNLOAD_BASE_URL.isBlank()
            || DOWNLOAD_SHA256 == null || !DOWNLOAD_SHA256.matches("(?i)[a-f0-9]{64}")) {
            throw new IllegalArgumentException("Invalid limbo settings");
        }
        // Скачанная обёртка грузит нативную библиотеку: только HTTPS.
        URI uri;
        try {
            uri = URI.create(DOWNLOAD_BASE_URL);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Invalid limbo download URL", exception);
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IllegalArgumentException("Limbo download URL must be https:// and contain a host");
        }
        if (!Set.of("1.8.8", "1.12.2", "1.16.5", "latest").contains(version())) {
            throw new IllegalArgumentException("version: нужно 1.8.8, 1.12.2, 1.16.5 или latest, а не '" + version() + "'");
        }
        if (MEMORY_MB != 0 && MEMORY_MB < 64) {
            throw new IllegalArgumentException("memory-mb: нужно 0 или не меньше 64, а не " + MEMORY_MB);
        }
        if (RULES == null) {
            RULES = new Rules();
        }
        RULES.check();
        WORLD.check();
        forwarding();
        checkExtras();
    }

    public String version() {
        return VERSION == null || VERSION.isBlank() ? "latest" : VERSION.trim().toLowerCase(Locale.ROOT);
    }

    /** {@code automatic}, {@code current} или путь к исполняемому файлу java. */
    public String java() {
        return JAVA == null || JAVA.isBlank() ? "automatic" : JAVA.trim();
    }

    public List<String> jvmFlags() {
        return JVM_FLAGS == null ? List.of() : JVM_FLAGS.stream().filter(flag -> flag != null && !flag.isBlank()).toList();
    }

    /** Пересылка с раскрытыми {@code ${ENV:...}}; в сам файл секреты не записываются. */
    public LimboForwarding forwarding() {
        return LimboForwarding.of(FORWARDING.MODE, SecretResolver.resolve(FORWARDING.SECRET),
            FORWARDING.TOKENS == null ? null : FORWARDING.TOKENS.stream().map(SecretResolver::resolve).toList());
    }

    /** Все поля совпадают: иначе для новых настроек Limbo нужен перезапуск. */
    public boolean sameAs(LimboFile other) {
        return other != null && FieldCompare.same(this, other);
    }

    /** Все поля, кроме правил лобби: если совпали, правила применяются без перезапуска Limbo. */
    public boolean sameApartFromRules(LimboFile other) {
        return other != null && FieldCompare.sameExcept(this, other, "RULES");
    }

    public static class World {
        @ConfigComment({
            "Измерение (по умолчанию nether — ад: без неба и дождя, тёмный фон, лобби выглядит аккуратнее):",
            "overworld — обычный мир.",
            "nether — ад.",
            "end — край.",
        })
        public String DIMENSION = "nether";

        @ConfigComment({
            "Только pico: сообщение в чат при входе в лобби. Пусто — молчит.",
            "Поддерживает цвета вида <red>, <yellow>.",
        })
        public String WELCOME_MESSAGE = "";

        @ConfigComment("Только pico: строка над хотбаром (action bar). Пусто — нет.")
        public String ACTION_BAR = "";

        @ConfigComment({
            "Схематика Sponge (.schem версии 2 или 3), путь относительно папки pnAuth, например schematics/auth.schem.",
            "Ставится минимальным углом в 0 0 0. Пусто — пустой мир, игрок летает. Видна клиентам 1.13 и новее.",
            "Сохранить из WorldEdit: //schem save auth sponge.3",
        })
        public String SCHEMATIC = "";

        @ConfigComment({
            "Только paper: книга-инструкция у игрока в лобби, одна строка — одна страница. Пусто — книги нет.",
            "Пример:",
            "book:",
            "  - 'Это лобби. Введите /login или /register.'",
            "  - 'После входа вы попадёте на игровой сервер.'",
            "Пусто: []",
        })
        public List<String> BOOK = List.of();

        @ConfigComment("Где появляется игрок и куда смотрит.")
        public Spawn SPAWN = new Spawn();

        @ConfigComment({
            "Режим игры:",
            "survival — выживание.",
            "creative — творческий.",
            "adventure — приключение, блоки не ломаются.",
            "spectator — наблюдатель.",
        })
        public String GAME_MODE = "adventure";

        @ConfigComment("Разрешить полёт двойным пробелом. В пустом мире полёт включён всегда.")
        public boolean ALLOW_FLIGHT = false;

        @ConfigComment("Только pico: скорость полёта, обычная — 0.05.")
        public double FLYING_SPEED = 0.05;

        @ConfigComment("Сократить F3: координаты не видны.")
        public boolean REDUCED_DEBUG_INFO = true;

        @ConfigComment("Дальность прорисовки в чанках, 1–32. Не меньше размера схематики; чем меньше, тем легче.")
        public int VIEW_DISTANCE = 2;

        @ConfigComment({
            "Время суток:",
            "day — день.",
            "noon — полдень.",
            "night — ночь.",
            "midnight — полночь.",
            "число 0–24000 — точное время в тиках.",
        })
        public String TIME = "day";

        @ConfigComment("Остановить время. Действует на клиентах 1.21.5 и новее.")
        public boolean LOCK_TIME = true;

        @ConfigComment("Только pico: список игроков по Tab. Выключен по умолчанию, чтобы лобби не мигало лишним.")
        public TabList TAB_LIST = new TabList();

        @ConfigComment("Только pico: полоса босса сверху экрана.")
        public BossBar BOSS_BAR = new BossBar();

        @ConfigComment("Только pico: заголовок по центру экрана.")
        public Title TITLE = new Title();

        @ConfigComment("Только pico: нижняя граница мира — чтобы игрок не улетал вниз без конца.")
        public Boundaries BOUNDARIES = new Boundaries();

        public String dimension() {
            return oneOf("world.dimension", DIMENSION, Set.of("overworld", "nether", "end"));
        }

        public String gameMode() {
            return oneOf("world.game-mode", GAME_MODE, Set.of("survival", "creative", "adventure", "spectator"));
        }

        /** Страницы книги-инструкции без пустых. */
        public List<String> book() {
            return BOOK == null ? List.of() : BOOK.stream().filter(page -> page != null && !page.isBlank()).toList();
        }

        public String schematic() {
            return SCHEMATIC == null ? "" : SCHEMATIC.trim();
        }

        public String time() {
            return TIME == null ? "" : TIME.trim().toLowerCase(Locale.ROOT);
        }

        public void check() {
            if (SPAWN == null) {
                SPAWN = new Spawn();
            }
            if (TAB_LIST == null) {
                TAB_LIST = new TabList();
            }
            if (BOSS_BAR == null) {
                BOSS_BAR = new BossBar();
            }
            if (TITLE == null) {
                TITLE = new Title();
            }
            if (BOUNDARIES == null) {
                BOUNDARIES = new Boundaries();
            }
            dimension();
            gameMode();
            String time = time();
            if (!Set.of("day", "noon", "night", "midnight").contains(time)
                && !(time.matches("\\d{1,5}") && Integer.parseInt(time) <= 24_000)) {
                throw new IllegalArgumentException(
                    "world.time: нужно day, noon, night, midnight или число от 0 до 24000, а не '" + time + "'");
            }
            if (VIEW_DISTANCE < 1 || VIEW_DISTANCE > 32) {
                throw new IllegalArgumentException("world.view-distance: нужно от 1 до 32, а не " + VIEW_DISTANCE);
            }
            if (!Double.isFinite(SPAWN.X) || !Double.isFinite(SPAWN.Y) || !Double.isFinite(SPAWN.Z)
                || !Float.isFinite(SPAWN.YAW) || !Float.isFinite(SPAWN.PITCH)) {
                throw new IllegalArgumentException("world.spawn: координаты должны быть обычными числами");
            }
            if (!Double.isFinite(FLYING_SPEED) || FLYING_SPEED < 0) {
                throw new IllegalArgumentException("world.flying-speed: нужно число не меньше 0, а не " + FLYING_SPEED);
            }
            BOSS_BAR.check();
            TITLE.check();
        }

        private static String oneOf(String key, String value, Set<String> allowed) {
            String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
            if (!allowed.contains(normalized)) {
                throw new IllegalArgumentException(
                    key + ": нужно одно из " + allowed.stream().sorted().toList() + ", а не '" + value + "'");
            }
            return normalized;
        }
    }

    public static class Rules {
        @ConfigComment("Разрешить писать в чат.")
        public boolean CHAT = false;

        @ConfigComment({
            "Команды, которые можно вводить в лобби (без /). Остальные запрещены.",
            "Пример:",
            "commands:",
            "  - rules",
            "Пусто: []",
        })
        public List<String> COMMANDS = List.of();

        @ConfigComment("Разрешить ломать и ставить блоки.")
        public boolean BUILD = false;

        @ConfigComment("Разрешить пользоваться предметами и блоками (двери, рычаги, сундуки).")
        public boolean INTERACT = false;

        @ConfigComment("Разрешить выбрасывать предметы.")
        public boolean DROP = false;

        @ConfigComment("Разрешить получать урон. Выключено — игрок бессмертен.")
        public boolean DAMAGE = false;

        @ConfigComment("Разрешить появление мобов.")
        public boolean MOBS = false;

        @ConfigComment("Разрешить голод. Выключено — еда не убывает.")
        public boolean HUNGER = false;

        @ConfigComment("Игроки видят друг друга. Выключено — каждый один в лобби.")
        public boolean SEE_EACH_OTHER = false;

        @ConfigComment("Показывать сообщения о входе и выходе.")
        public boolean JOIN_MESSAGES = false;

        @ConfigComment("Режим игры при входе: survival, creative, adventure или spectator. Пусто — как настроит сервер.")
        public String GAME_MODE = "";

        public List<String> commands() {
            return COMMANDS == null ? List.of() : COMMANDS.stream()
                .filter(command -> command != null && !command.isBlank()).map(String::trim).toList();
        }

        void check() {
            String mode = GAME_MODE == null ? "" : GAME_MODE.trim().toLowerCase(Locale.ROOT);
            if (!mode.isEmpty() && !Set.of("survival", "creative", "adventure", "spectator").contains(mode)) {
                throw new IllegalArgumentException(
                    "rules.game-mode: нужно survival, creative, adventure, spectator или пусто, а не '" + GAME_MODE + "'");
            }
        }
    }

    public static class Spawn {
        @ConfigComment("Координата X.")
        public double X = 0.5;

        @ConfigComment("Высота.")
        public double Y = 64.0;

        @ConfigComment("Координата Z.")
        public double Z = 0.5;

        @ConfigComment("Поворот головы влево-вправо.")
        public float YAW = 0.0f;

        @ConfigComment("Наклон головы вверх-вниз.")
        public float PITCH = 0.0f;
    }

    public static class TabList {
        @ConfigComment("Показывать список игроков по Tab.")
        public boolean ENABLED = false;

        @ConfigComment("Текст над списком. Пусто — нет.")
        public String HEADER = "";

        @ConfigComment("Текст под списком. Пусто — нет.")
        public String FOOTER = "";

        @ConfigComment("Показывать самого игрока в списке.")
        public boolean PLAYER_LISTED = true;
    }

    public static class BossBar {
        @ConfigComment("Показывать полосу босса.")
        public boolean ENABLED = false;

        @ConfigComment("Текст на полосе.")
        public String TITLE = "";

        @ConfigComment("Заполненность полосы, от 0.0 до 1.0.")
        public double HEALTH = 1.0;

        @ConfigComment("Цвет: pink, blue, red, green, yellow, purple, white.")
        public String COLOR = "pink";

        @ConfigComment("Деления: 0 — сплошная, 1 — 6, 2 — 10, 3 — 12, 4 — 20 насечек.")
        public int DIVISION = 0;

        void check() {
            if (!Double.isFinite(HEALTH) || HEALTH < 0 || HEALTH > 1) {
                throw new IllegalArgumentException("world.boss-bar.health: нужно от 0.0 до 1.0, а не " + HEALTH);
            }
            String color = COLOR == null ? "" : COLOR.trim().toLowerCase(Locale.ROOT);
            if (!Set.of("pink", "blue", "red", "green", "yellow", "purple", "white").contains(color)) {
                throw new IllegalArgumentException(
                    "world.boss-bar.color: нужно pink, blue, red, green, yellow, purple или white, а не '" + COLOR + "'");
            }
            if (DIVISION < 0 || DIVISION > 4) {
                throw new IllegalArgumentException("world.boss-bar.division: нужно от 0 до 4, а не " + DIVISION);
            }
        }

        public String color() {
            return COLOR == null ? "pink" : COLOR.trim().toLowerCase(Locale.ROOT);
        }
    }

    public static class Title {
        @ConfigComment("Показывать заголовок по центру.")
        public boolean ENABLED = false;

        @ConfigComment("Крупная строка.")
        public String TITLE = "";

        @ConfigComment("Строка помельче под ней.")
        public String SUBTITLE = "";

        @ConfigComment("Появление, в тиках (20 тиков = 1 секунда).")
        public int FADE_IN = 10;

        @ConfigComment("Сколько висит, в тиках.")
        public int STAY = 70;

        @ConfigComment("Исчезновение, в тиках.")
        public int FADE_OUT = 20;

        void check() {
            if (FADE_IN < 0 || STAY < 0 || FADE_OUT < 0) {
                throw new IllegalArgumentException("world.title: fade-in, stay и fade-out не могут быть меньше 0");
            }
        }
    }

    public static class Boundaries {
        @ConfigComment("Держать игрока выше нижней границы.")
        public boolean ENABLED = true;

        @ConfigComment("Нижняя граница по высоте.")
        public int MIN_Y = -64;

        @ConfigComment("Сообщение при попытке упасть ниже. Пусто — молча телепортирует назад.")
        public String TELEPORT_MESSAGE = "";
    }

    public static class Forwarding {
        @ConfigComment({
            "AUTO — взять из velocity.toml или config.yml BungeeCord (секрет Velocity читается сам).",
            "NONE — ничего не передавать.",
            "LEGACY — старый способ BungeeCord.",
            "BUNGEE_GUARD — BungeeCord с токенами из tokens.",
            "MODERN — способ Velocity с секретом из secret.",
        })
        public String MODE = "AUTO";

        @ConfigComment("Секрет Velocity для MODERN. Можно ${ENV:ИМЯ}.")
        @ConfigSecret
        public String SECRET = "";

        @ConfigComment({
            "Токены BungeeGuard для BUNGEE_GUARD.",
            "Пример:",
            "tokens:",
            "  - 'первый-токен'",
            "  - 'второй-токен'",
            "Пусто: []",
        })
        @ConfigSecret
        public List<String> TOKENS = List.of();
    }

}
