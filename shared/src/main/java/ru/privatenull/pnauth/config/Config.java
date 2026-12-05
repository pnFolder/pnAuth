package ru.privatenull.pnauth.config;

import ru.privatenull.pnauth.config.texts.Texts;
import ru.privatenull.pnauth.config.files.FiguresFile;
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

/**
 * Действующие настройки: класс файла и поле, без строк. {@code Config.NETWORK.CLUSTER.SINGLE_SESSION} —
 * это {@code config.yml → network.cluster.single-session}. Меняются только когда pnAuth принял настройки и запускается с ними:
 * отклонённый {@code /auth reload} сюда не попадает.
 */
public final class Config {
    public static volatile MainFile MAIN = new MainFile();
    public static volatile DatabaseFile DATABASE = new DatabaseFile();
    public static volatile ServersFile SERVERS = new ServersFile();
    public static volatile CommandsFile COMMANDS = new CommandsFile();
    public static volatile SecurityFile SECURITY = new SecurityFile();
    public static volatile LoginMethodsFile METHODS = new LoginMethodsFile();
    public static volatile MessengersFile MESSENGERS = new MessengersFile();
    public static volatile NetworkFile NETWORK = new NetworkFile();
    public static volatile LimboFile LIMBO = new LimboFile();
    public static volatile PaperFile PAPER = new PaperFile();
    public static volatile FiguresFile FIGURES = new FiguresFile();
    /** Тексты из {@code texts/} на выбранном языке; ставятся вместе с {@code Messages.use}. */
    public static volatile Texts TEXTS = new Texts();

    private Config() {
    }

    public static void use(PnAuthYamlConfig yaml) {
        MAIN = yaml.main;
        DATABASE = yaml.database;
        SERVERS = yaml.servers;
        COMMANDS = yaml.commands;
        SECURITY = yaml.security;
        METHODS = yaml.methods;
        MESSENGERS = yaml.messengers;
        NETWORK = yaml.network;
        LIMBO = yaml.limbo;
        PAPER = yaml.paper;
        FIGURES = yaml.figures;
    }
}
