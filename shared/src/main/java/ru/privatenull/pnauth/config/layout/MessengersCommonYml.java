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
    "pnAuth: привязка мессенджеров и защита аккаунта из бота.",
    "Проверить: /link.",
    "Связано: telegram.yml, vk.yml, discord.yml.",
})
public class MessengersCommonYml {
    public MessengersFile.Link LINK = new MessengersFile().LINK;

    public MessengersFile.Protection PROTECTION = new MessengersFile().PROTECTION;

    public MessengersFile.Flood FLOOD = new MessengersFile().FLOOD;

    public Commands COMMANDS = new Commands();

    public static final class Commands {
        public CommandsFile.Command LINK = new CommandsFile().LINK;
    }

    public MessengerTexts MESSAGES = new MessengerTexts();

    /** Файл на нужном языке: настройки одни и те же, меняются только тексты. */
    public static MessengersCommonYml of(String locale) {
        MessengersCommonYml file = new MessengersCommonYml();
        if (!"ru".equals(locale)) {
            file.MESSAGES.english();
        }
        return file;
    }
}
