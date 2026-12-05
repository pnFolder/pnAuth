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
import ru.privatenull.pnauth.verification.telegram.TelegramConfig;

@ConfigComment({
    "pnAuth: бот Telegram.",
    "Проверить: /link в игре, затем код боту.",
    "Связано: common.yml.",
})
public class TelegramYml {
    public MessengersFile.Bot BOT = new MessengersFile().TELEGRAM;

    public boolean TELEGRAM_WIDGET = new MessengersFile().TELEGRAM_WIDGET;

    public boolean TELEGRAM_RICH = new MessengersFile().TELEGRAM_RICH;

    public MessengersFile.MiniApp TELEGRAM_MINI_APP = new MessengersFile().TELEGRAM_MINI_APP;

    public MessengersFile.Banners BANNERS = new MessengersFile().BANNERS;

    public BotTexts MESSAGES = TelegramConfig.defaultTexts("ru").messages;

    public BotButtons BUTTONS = TelegramConfig.defaultTexts("ru").buttons;

    /** Файл на нужном языке: настройки одни и те же, меняются только тексты. */
    public static TelegramYml of(String locale) {
        TelegramYml file = new TelegramYml();
        if (!"ru".equals(locale)) {
            BotTextsFile texts = TelegramConfig.defaultTexts(locale);
            file.MESSAGES = texts.messages;
            file.BUTTONS = texts.buttons;
        }
        return file;
    }
}
