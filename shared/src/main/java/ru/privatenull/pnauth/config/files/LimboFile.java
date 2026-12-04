package ru.privatenull.pnauth.config.files;

import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ConfigSecret;
import ru.privatenull.pnauth.config.settings.LimboSettings;

import java.util.List;

/** Файл {@code limbo.yml}: встроенный лёгкий сервер, где игрок ждёт входа. */
@ConfigComment({
    "pnAuth: встроенный Limbo — лёгкий сервер, где игрок вводит пароль.",
    "Чтобы игроки входили в нём, его server-name должен стоять в servers.yml → auth.",
    "Связано: имя сервера должно стоять в servers.yml → auth.",
    "Изменили файл — перезапустите прокси.",
})
public class LimboFile {
    @ConfigComment({
        "Какой сервер запускать:",
        "pico      — PicoLimbo: от 5 МБ памяти, схематики .schem, Java не нужна;",
        "nanolimbo — NanoLimbo: около 100 МБ, пустой мир без схематик, отдельная Java;",
        "paper     — настоящий Paper: от 1 ГБ, плоский мир, нужен accept-eula.",
    })
    public String PROVIDER = "pico";

    @ConfigComment("Запускать Limbo вместе с pnAuth.")
    public boolean ENABLED = false;

    @ConfigComment("Имя сервера на прокси. Добавьте его в servers.yml → auth.")
    public String SERVER_NAME = "auth";

    @ConfigComment("Адрес и порт Limbo. Порт 0 — pnAuth возьмёт свободный.")
    public String HOST = "127.0.0.1";

    @ConfigComment("Порт Limbo. 0 — pnAuth возьмёт свободный.")
    public int PORT = 25_566;

    @ConfigComment("Скачать PicoLimbo, если его нет. Адрес и контрольная сумма — только для своего зеркала.")
    public boolean AUTO_DOWNLOAD = true;

    @ConfigComment("Откуда качать PicoLimbo. Меняйте только на своё зеркало.")
    public String DOWNLOAD_BASE_URL = LimboSettings.OFFICIAL_DOWNLOAD_BASE_URL;

    @ConfigComment("Контрольная сумма скачанного файла: с другой суммой он не запустится.")
    public String DOWNLOAD_SHA256 = LimboSettings.OFFICIAL_DOWNLOAD_SHA256;

    @ConfigComment("Мир, в котором игрок ждёт входа. Изменения применяются после перезапуска прокси.")
    public World WORLD = new World();

    @ConfigComment("Передача данных игрока от прокси. Обычно менять не нужно.")
    public Forwarding FORWARDING = new Forwarding();

    @ConfigComment({
        "true — вы сами ведёте limbo/pico_limbo.toml: секции world и forwarding выше не применяются.",
    })
    public boolean CUSTOM_TOML = false;

    @ConfigComment("Только paper: версия 1.8.8, 1.12.2, 1.16.5 или latest.")
    public String VERSION = "latest";

    @ConfigComment("Только paper: вы принимаете EULA Minecraft (https://aka.ms/MinecraftEULA).")
    public boolean ACCEPT_EULA = false;

    @ConfigComment("Только paper: менять ли погоду.")
    public boolean WEATHER = false;

    @ConfigComment({
        "nanolimbo и paper: откуда взять Java.",
        "automatic — pnAuth сам скачает подходящую (Eclipse Temurin); current — Java прокси; или путь к java.",
    })
    public String JAVA = "automatic";

    @ConfigComment("nanolimbo и paper: лимит памяти в МБ. 0 — 128 для nanolimbo, 1024 для paper.")
    public int MEMORY_MB = 0;

    @ConfigComment("nanolimbo и paper: дополнительные флаги JVM.")
    public List<String> JVM_FLAGS = List.of();

    public static class World {
        @ConfigComment("Измерение: overworld, nether или end.")
        public String DIMENSION = "overworld";

        @ConfigComment({
            "Схематика Sponge (.schem версии 2 или 3), путь относительно папки pnAuth, например schematics/auth.schem.",
            "Ставится минимальным углом в 0 0 0. Пусто — пустой мир, игрок летает. Видна клиентам 1.13 и новее.",
            "Сохранить из WorldEdit: //schem save auth sponge.3",
        })
        public String SCHEMATIC = "";

        @ConfigComment("Где появляется игрок и куда смотрит.")
        public Spawn SPAWN = new Spawn();

        @ConfigComment("Режим игры: survival, creative, adventure или spectator.")
        public String GAME_MODE = "adventure";

        @ConfigComment("Разрешить полёт двойным пробелом. В пустом мире полёт включён всегда.")
        public boolean ALLOW_FLIGHT = false;

        @ConfigComment("Сократить F3: координаты не видны.")
        public boolean REDUCED_DEBUG_INFO = true;

        @ConfigComment("Дальность прорисовки в чанках, 1–32. Не меньше размера схематики; чем меньше, тем легче.")
        public int VIEW_DISTANCE = 2;

        @ConfigComment("Время суток: day, noon, night, midnight или тики 0–24000.")
        public String TIME = "day";

        @ConfigComment("Остановить время. Действует на клиентах 1.21.5 и новее.")
        public boolean LOCK_TIME = true;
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

    public static class Forwarding {
        @ConfigComment({
            "AUTO — взять из velocity.toml или config.yml BungeeCord (секрет Velocity читается сам).",
            "Вручную: NONE, LEGACY, BUNGEE_GUARD или MODERN.",
        })
        public String MODE = "AUTO";

        @ConfigComment("Секрет Velocity для MODERN. Можно ${ENV:ИМЯ}.")
        @ConfigSecret
        public String SECRET = "";

        @ConfigComment("Токены BungeeGuard для BUNGEE_GUARD.")
        @ConfigSecret
        public List<String> TOKENS = List.of();
    }

}
