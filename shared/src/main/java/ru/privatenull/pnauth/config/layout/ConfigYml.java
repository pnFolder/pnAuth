package ru.privatenull.pnauth.config.layout;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.pnfolder.pnlibrary.api.config.ConfigComment;
import ru.privatenull.pnauth.config.files.*;
import ru.privatenull.pnauth.config.texts.*;
import ru.privatenull.pnauth.message.Message;
import ru.privatenull.pnauth.message.MessageFormat;
import ru.privatenull.pnauth.verification.bot.*;

@ConfigComment({
    "pnAuth: главный файл — язык, база, сеть и Hub, серверы, виртуальный сервер.",
    "Вход: папка login. Боты: папка messengers. Защита: папка protection. Админ: admin.yml.",
    "Проверить: /pnauth config.",
})
public class ConfigYml {
    @ConfigComment("Версия настроек. Не меняйте.")
    public int CONFIG_VERSION = 1;

    public String LOCALE = "ru";

    public MessageFormat TEXT_FORMAT = MessageFormat.MINI_MESSAGE;

    public DatabaseFile DATABASE = new DatabaseFile();

    public NetworkFile NETWORK = new NetworkFile();

    public ServersFile SERVERS = new ServersFile();

    public LimboFile LIMBO = new LimboFile();

    public MainFile.Formats FORMATS = new MainFile().FORMATS;

    public Commands COMMANDS = new Commands();

    public static final class Commands {
        public CommandsFile.Command AUTH = new CommandsFile().AUTH;
        public CommandsFile.Command STATUS = new CommandsFile().STATUS;
    }

    public Map<String, String> SHORTCUTS = new CommandsFile().SHORTCUTS;

    public Messages MESSAGES = new Messages();

    public static final class Messages {
        public Message ONLY_PLAYER = new CommandTexts().ONLY_PLAYER;
        public Message OPERATION_ERROR = new CommandTexts().OPERATION_ERROR;
        public Message NO_PERMISSION = new CommandTexts().NO_PERMISSION;
        public Message COMMAND_COOLDOWN = new CommandTexts().COMMAND_COOLDOWN;
        public Message PLAYER_NOT_FOUND = new CommandTexts().PLAYER_NOT_FOUND;
        public Message HELP = new CommandTexts().HELP;
        public CommandTexts.Usage USAGE = new CommandTexts().USAGE;
        public CommandTexts.Result RESULT = new CommandTexts().RESULT;
        public CommandSectionTexts.Security SECURITY = new CommandTexts().SECURITY;
        public CommandTexts.Status STATUS = new CommandTexts().STATUS;

        void english() {
            CommandTexts texts = new CommandTexts();
            texts.english();
            ONLY_PLAYER = texts.ONLY_PLAYER;
            OPERATION_ERROR = texts.OPERATION_ERROR;
            NO_PERMISSION = texts.NO_PERMISSION;
            COMMAND_COOLDOWN = texts.COMMAND_COOLDOWN;
            PLAYER_NOT_FOUND = texts.PLAYER_NOT_FOUND;
            HELP = texts.HELP;
            USAGE = texts.USAGE;
            RESULT = texts.RESULT;
            SECURITY = texts.SECURITY;
            STATUS = texts.STATUS;
        }
    }

    /** Файл на нужном языке: настройки одни и те же, меняются только тексты. */
    public static ConfigYml of(String locale) {
        ConfigYml file = new ConfigYml();
        if (!"ru".equals(locale)) {
            file.MESSAGES.english();
        }
        return file;
    }
}
