package ru.privatenull.pnauth.config;

import ru.privatenull.pnauth.verification.bot.BotTextsFile;
import ru.privatenull.pnauth.config.files.FiguresFile;
import java.util.List;
import java.time.Duration;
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

import java.util.LinkedHashMap;
import java.util.Map;

/** Все файлы настроек pnAuth вместе: по полю на файл из {@link ConfigLayout} и тексты из {@code texts/}. */
public class PnAuthYamlConfig {
    public MainFile main = new MainFile();

    public DatabaseFile database = new DatabaseFile();

    public ServersFile servers = new ServersFile();

    public CommandsFile commands = new CommandsFile();

    public SecurityFile security = new SecurityFile();

    public LoginMethodsFile methods = new LoginMethodsFile();

    public MessengersFile messengers = new MessengersFile();

    public NetworkFile network = new NetworkFile();

    public LimboFile limbo = new LimboFile();

    public PaperFile paper = new PaperFile();

    public FiguresFile figures = new FiguresFile();

    /** Тексты ботов; {@code null} — встроенные. */
    public BotTextsFile telegramTexts;
    public BotTextsFile vkTexts;
    public BotTextsFile discordTexts;

    /** Тексты всех файлов настроек: ключ {@code a.b.c} в kebab-case → текст. */
    public Map<String, Object> texts = new LinkedHashMap<>();

    /** Только основное: без дополнительных проверок, сессий и капчи. Для Hub без настроек и тестов. */
    public static PnAuthYamlConfig plain() {
        PnAuthYamlConfig files = new PnAuthYamlConfig();
        files.security = SecurityFile.plain();
        files.main.LOGIN.TIMEOUT = Duration.ofSeconds(60);
        files.methods.SESSION.IGNORE_IPS = List.of();
        files.methods.SESSION.CLIENT.ENABLED = false;
        files.methods.CAPTCHA.MODES = List.of("chat");
        return files;
    }
}
