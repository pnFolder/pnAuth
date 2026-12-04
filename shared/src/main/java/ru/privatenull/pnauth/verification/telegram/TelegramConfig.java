package ru.privatenull.pnauth.verification.telegram;

import ru.privatenull.pnauth.config.files.MessengersFile;
import ru.privatenull.pnauth.verification.bot.BotButtons;
import ru.privatenull.pnauth.verification.bot.BotTexts;
import ru.privatenull.pnauth.verification.bot.BotTextsFile;
import ru.privatenull.pnauth.verification.bot.ChatBot;
import ru.privatenull.pnauth.verification.bot.Markup;

/** Настройки бота из {@code messengers.yml → telegram} вместе с текстами из {@code texts/telegram.yml}. */
public class TelegramConfig {
    public boolean enabled = false;
    public String token = "";
    public String apiUrl = "";
    public int maxAccountsPerChat = 10;
    public int linkCodeMinutes = 5;
    public int loginTimeoutSeconds = 120;
    /** Публичный HTTPS-адрес мини-приложения; пусто — приложения нет. */
    public String appUrl = "";
    public String appHost = "127.0.0.1";
    public int appPort = 8790;
    /** Карточка аккаунта виджетом прямо в сообщении. */
    public boolean widget;
    /** Карточки с таблицей (Rich Messages). */
    public boolean rich;
    /** Картинки над сообщениями. */
    public ru.privatenull.pnauth.verification.bot.Banners banners = ru.privatenull.pnauth.verification.bot.Banners.NONE;
    public BotTexts texts = BotTexts.forLocale("ru", Markup.HTML);
    public BotButtons buttons = new BotButtons();

    /** Тексты и кнопки по умолчанию для {@code texts/telegram.yml}. */
    public static BotTextsFile defaultTexts(String locale) {
        return BotTextsFile.forLocale(locale, Markup.HTML, "en".equalsIgnoreCase(locale == null ? "" : locale.trim()) ? "The bot opens and the code is sent for you" : "Бот откроется, и код отправится сам");
    }

    /** Настройки по умолчанию и встроенные тексты на языке {@code locale}. */
    public static TelegramConfig forLocale(String locale) {
        return of(new MessengersFile().telegram, defaultTexts(locale));
    }

    public static TelegramConfig of(MessengersFile.Bot settings, BotTextsFile texts) {
        TelegramConfig config = new TelegramConfig();
        MessengersFile.Bot value = settings != null ? settings : new MessengersFile.Bot();
        config.enabled = value.enabled;
        config.token = value.token == null ? null : value.token.replaceAll("\\s", "");
        config.apiUrl = value.apiUrl;
        config.maxAccountsPerChat = value.maxAccounts;
        config.linkCodeMinutes = minutes(value.codeLifetime);
        config.loginTimeoutSeconds = seconds(value.loginTimeout);
        BotTextsFile file = texts != null ? texts : new BotTextsFile();
        config.texts = file.messages != null ? file.messages : BotTexts.forLocale("ru", Markup.HTML);
        config.buttons = file.buttons != null ? file.buttons : new BotButtons();
        return config;
    }

    public TelegramConfig miniApp(MessengersFile.MiniApp app) {
        if (app != null && app.enabled) {
            appUrl = app.publicUrl == null ? "" : app.publicUrl.trim();
            appHost = app.host;
            appPort = app.port;
        }
        return this;
    }

    public TelegramConfig widget(boolean enabled) {
        this.widget = enabled;
        return this;
    }

    public TelegramConfig rich(boolean enabled) {
        this.rich = enabled;
        return this;
    }

    public TelegramConfig banners(ru.privatenull.pnauth.verification.bot.Banners value) {
        this.banners = value;
        return this;
    }

    private static int minutes(java.time.Duration value) {
        return value == null ? 5 : (int) Math.max(1, (value.toSeconds() + 59) / 60);
    }

    private static int seconds(java.time.Duration value) {
        return value == null ? 120 : (int) Math.min(Integer.MAX_VALUE, value.toSeconds());
    }

    ChatBot.Limits limits() {
        return new ChatBot.Limits(maxAccountsPerChat, linkCodeMinutes, loginTimeoutSeconds);
    }
}
