package ru.privatenull.pnauth.verification.discord;

import ru.privatenull.pnauth.config.files.MessengersFile;
import ru.privatenull.pnauth.verification.bot.BotButtons;
import ru.privatenull.pnauth.verification.bot.BotTexts;
import ru.privatenull.pnauth.verification.bot.BotTextsFile;
import ru.privatenull.pnauth.verification.bot.ChatBot;
import ru.privatenull.pnauth.verification.bot.Markup;

/** Настройки бота из {@code messengers.yml → discord} вместе с текстами из {@code texts/discord.yml}. */
public class DiscordConfig {
    public boolean enabled = false;
    public String token = "";
    public String apiUrl = "";
    public int maxAccountsPerChat = 10;
    public int linkCodeMinutes = 5;
    public int loginTimeoutSeconds = 120;
    public BotTexts texts = BotTexts.forLocale("ru", Markup.MARKDOWN);
    public BotButtons buttons = new BotButtons();

    /** Тексты и кнопки по умолчанию для {@code texts/discord.yml}. */
    public static BotTextsFile defaultTexts(String locale) {
        return BotTextsFile.forLocale(locale, Markup.MARKDOWN, "en".equalsIgnoreCase(locale == null ? "" : locale.trim()) ? "The bot profile opens: press Message and send the code" : "Откроется профиль бота: нажмите «Написать» и отправьте код");
    }

    /** Настройки по умолчанию и встроенные тексты на языке {@code locale}. */
    public static DiscordConfig forLocale(String locale) {
        return of(new MessengersFile().discord, defaultTexts(locale));
    }

    public static DiscordConfig of(MessengersFile.Bot settings, BotTextsFile texts) {
        DiscordConfig config = new DiscordConfig();
        MessengersFile.Bot value = settings != null ? settings : new MessengersFile.Bot();
        config.enabled = value.enabled;
        config.token = value.token;
        config.apiUrl = value.apiUrl;
        config.maxAccountsPerChat = value.maxAccounts;
        config.linkCodeMinutes = minutes(value.codeLifetime);
        config.loginTimeoutSeconds = seconds(value.loginTimeout);
        BotTextsFile file = texts != null ? texts : new BotTextsFile();
        config.texts = file.messages != null ? file.messages : BotTexts.forLocale("ru", Markup.MARKDOWN);
        config.buttons = file.buttons != null ? file.buttons : new BotButtons();
        return config;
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
