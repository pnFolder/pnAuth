package ru.privatenull.pnauth.config.files;

import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ConfigSecret;
import ru.privatenull.pnauth.config.settings.LimboSettings;

import java.util.List;

/** Файл {@code limbo.yml}: встроенный лёгкий сервер, где игрок ждёт входа. */
@ConfigComment({
    "pnAuth: встроенный Limbo — лёгкий сервер, где игрок вводит пароль.",
    "Чтобы игроки входили в нём, его server-name должен стоять в servers.yml → auth.",
})
public class LimboFile {
    @ConfigComment({
        "Какой сервер запускать:",
        "pico      — PicoLimbo: от 5 МБ памяти, схематики .schem, Java не нужна;",
        "nanolimbo — NanoLimbo: около 100 МБ, пустой мир без схематик, отдельная Java;",
        "paper     — настоящий Paper: от 1 ГБ, плоский мир, нужен accept-eula.",
    })
    public String provider = "pico";

    @ConfigComment("Запускать Limbo вместе с pnAuth.")
    public boolean enabled = false;

    @ConfigComment("Имя сервера на прокси. Добавьте его в servers.yml → auth.")
    public String serverName = "auth";

    @ConfigComment("Адрес и порт Limbo. Порт 0 — pnAuth возьмёт свободный.")
    public String host = "127.0.0.1";

    public int port = 25_566;

    @ConfigComment("Скачать PicoLimbo, если его нет. Адрес и контрольная сумма — только для своего зеркала.")
    public boolean autoDownload = true;

    public String downloadBaseUrl = LimboSettings.OFFICIAL_DOWNLOAD_BASE_URL;

    public String downloadSha256 = LimboSettings.OFFICIAL_DOWNLOAD_SHA256;

    @ConfigComment("Мир, в котором игрок ждёт входа. Изменения применяются после перезапуска прокси.")
    public World world = new World();

    @ConfigComment("Передача данных игрока от прокси. Обычно менять не нужно.")
    public Forwarding forwarding = new Forwarding();

    @ConfigComment({
        "true — вы сами ведёте limbo/pico_limbo.toml: секции world и forwarding выше не применяются.",
    })
    public boolean customToml = false;

    @ConfigComment("Только paper: версия 1.8.8, 1.12.2, 1.16.5 или latest.")
    public String version = "latest";

    @ConfigComment("Только paper: вы принимаете EULA Minecraft (https://aka.ms/MinecraftEULA).")
    public boolean acceptEula = false;

    @ConfigComment("Только paper: менять ли погоду.")
    public boolean weather = false;

    @ConfigComment({
        "nanolimbo и paper: откуда взять Java.",
        "automatic — pnAuth сам скачает подходящую (Eclipse Temurin); current — Java прокси; или путь к java.",
    })
    public String java = "automatic";

    @ConfigComment("nanolimbo и paper: лимит памяти в МБ. 0 — 128 для nanolimbo, 1024 для paper.")
    public int memoryMb = 0;

    @ConfigComment("nanolimbo и paper: дополнительные флаги JVM.")
    public List<String> jvmFlags = List.of();

    public static class World {
        @ConfigComment("Измерение: overworld, nether или end.")
        public String dimension = "overworld";

        @ConfigComment({
            "Схематика Sponge (.schem версии 2 или 3), путь относительно папки pnAuth, например schematics/auth.schem.",
            "Ставится минимальным углом в 0 0 0. Пусто — пустой мир, игрок летает. Видна клиентам 1.13 и новее.",
            "Сохранить из WorldEdit: //schem save auth sponge.3",
        })
        public String schematic = "";

        @ConfigComment("Где появляется игрок и куда смотрит.")
        public Spawn spawn = new Spawn();

        @ConfigComment("Режим игры: survival, creative, adventure или spectator.")
        public String gameMode = "adventure";

        @ConfigComment("Разрешить полёт двойным пробелом. В пустом мире полёт включён всегда.")
        public boolean allowFlight = false;

        @ConfigComment("Сократить F3: координаты не видны.")
        public boolean reducedDebugInfo = true;

        @ConfigComment("Дальность прорисовки в чанках, 1–32. Не меньше размера схематики; чем меньше, тем легче.")
        public int viewDistance = 2;

        @ConfigComment("Время суток: day, noon, night, midnight или тики 0–24000.")
        public String time = "day";

        @ConfigComment("Остановить время. Действует на клиентах 1.21.5 и новее.")
        public boolean lockTime = true;
    }

    public static class Spawn {
        public double x = 0.5;

        public double y = 64.0;

        public double z = 0.5;

        public float yaw = 0.0f;

        public float pitch = 0.0f;
    }

    public static class Forwarding {
        @ConfigComment({
            "AUTO — взять из velocity.toml или config.yml BungeeCord (секрет Velocity читается сам).",
            "Вручную: NONE, LEGACY, BUNGEE_GUARD или MODERN.",
        })
        public String mode = "AUTO";

        @ConfigComment("Секрет Velocity для MODERN. Можно ${ENV:ИМЯ}.")
        @ConfigSecret
        public String secret = "";

        @ConfigComment("Токены BungeeGuard для BUNGEE_GUARD.")
        @ConfigSecret
        public List<String> tokens = List.of();
    }

}
