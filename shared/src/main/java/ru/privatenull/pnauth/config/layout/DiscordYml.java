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
import ru.privatenull.pnauth.verification.discord.DiscordConfig;

@ConfigComment({
    "pnAuth: бот Discord.",
    "Проверить: /link в игре, затем код боту.",
    "Связано: common.yml.",
})
public class DiscordYml {
    public MessengersFile.Discord BOT = new MessengersFile().DISCORD;

    public BotTexts MESSAGES = DiscordConfig.defaultTexts("ru").messages;

    public BotButtons BUTTONS = DiscordConfig.defaultTexts("ru").buttons;

    /** Файл на нужном языке: настройки одни и те же, меняются только тексты. */
    public static DiscordYml of(String locale) {
        DiscordYml file = new DiscordYml();
        if (!"ru".equals(locale)) {
            BotTextsFile texts = DiscordConfig.defaultTexts(locale);
            file.MESSAGES = texts.messages;
            file.BUTTONS = texts.buttons;
        }
        return file;
    }
}
