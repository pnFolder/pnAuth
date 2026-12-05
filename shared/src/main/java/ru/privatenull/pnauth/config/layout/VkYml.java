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
import ru.privatenull.pnauth.verification.vk.VkConfig;

@ConfigComment({
    "pnAuth: бот VK.",
    "Проверить: /link в игре, затем код боту.",
    "Связано: common.yml.",
})
public class VkYml {
    public MessengersFile.Vk BOT = new MessengersFile().VK;

    public BotTexts MESSAGES = VkConfig.defaultTexts("ru").messages;

    public BotButtons BUTTONS = VkConfig.defaultTexts("ru").buttons;

    /** Файл на нужном языке: настройки одни и те же, меняются только тексты. */
    public static VkYml of(String locale) {
        VkYml file = new VkYml();
        if (!"ru".equals(locale)) {
            BotTextsFile texts = VkConfig.defaultTexts(locale);
            file.MESSAGES = texts.messages;
            file.BUTTONS = texts.buttons;
        }
        return file;
    }
}
