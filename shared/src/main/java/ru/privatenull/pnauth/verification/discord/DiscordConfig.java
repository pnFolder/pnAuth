package ru.privatenull.pnauth.verification.discord;

import ru.privatenull.pnauth.config.files.MessengersFile;
import ru.privatenull.pnauth.verification.bot.BotButtons;
import ru.privatenull.pnauth.verification.bot.BotTexts;
import ru.privatenull.pnauth.verification.bot.BotTextsFile;
import ru.privatenull.pnauth.verification.bot.ChatBot;
import ru.privatenull.pnauth.verification.bot.Markup;
import java.time.Duration;
import java.util.List;

/** Настройки бота из {@code messengers/common.yml → discord} вместе с текстами из {@code messengers/discord.yml}. */
public class DiscordConfig {
    public boolean enabled = false;
    public String token = "";
    public String apiUrl = "";
    public int maxAccountsPerChat = 10;
    public int linkCodeMinutes = 5;
    public int loginTimeoutSeconds = 120;
    /** Канал на сервере, куда игрок присылает код; пусто — только личные сообщения. */
    public String linkChannel = "";
    /** Роли (id), любой из которых нужна для привязки через канал; пусто — любому. */
    public List<String> linkRoles = List.of();
    public boolean deleteCodeMessage = true;
    /** Куда ведёт кнопка «Помощь»; пусто — обычная кнопка бота. */
    public String helpUrl = "";
    public BotTexts texts = BotTexts.forLocale("ru", Markup.MARKDOWN);
    public BotButtons buttons = new BotButtons();

    /** Тексты и кнопки по умолчанию для {@code messengers/discord.yml}. */
    public static BotTextsFile defaultTexts(String locale) {
        return BotTextsFile.forLocale(locale, Markup.MARKDOWN, "en".equalsIgnoreCase(locale == null ? "" : locale.trim()) ? "The bot profile opens: press Message and send the code" : "Откроется профиль бота: нажмите «Написать» и отправьте код");
    }

    /** Настройки по умолчанию и встроенные тексты на языке {@code locale}. */
    public static DiscordConfig forLocale(String locale) {
        return of(new MessengersFile().DISCORD, defaultTexts(locale));
    }

    public static DiscordConfig of(MessengersFile.Bot settings, BotTextsFile texts) {
        DiscordConfig config = new DiscordConfig();
        MessengersFile.Bot value = settings != null ? settings : new MessengersFile.Bot();
        config.enabled = value.ENABLED;
        config.token = value.TOKEN;
        config.apiUrl = value.API_URL;
        config.maxAccountsPerChat = value.MAX_ACCOUNTS;
        config.linkCodeMinutes = minutes(value.CODE_LIFETIME);
        config.loginTimeoutSeconds = seconds(value.LOGIN_TIMEOUT);
        if (value instanceof MessengersFile.Discord discord) {
            config.linkChannel = discord.LINK_CHANNEL;
            config.linkRoles = discord.LINK_ROLES == null ? List.of() : discord.LINK_ROLES;
            config.deleteCodeMessage = discord.DELETE_CODE_MESSAGE;
            config.helpUrl = discord.HELP_URL;
        }
        BotTextsFile file = texts != null ? texts : new BotTextsFile();
        config.texts = file.messages != null ? file.messages : BotTexts.forLocale("ru", Markup.MARKDOWN);
        config.buttons = file.buttons != null ? file.buttons : new BotButtons();
        return config;
    }

    private static int minutes(Duration value) {
        return value == null ? 5 : (int) Math.max(1, (value.toSeconds() + 59) / 60);
    }

    private static int seconds(Duration value) {
        return value == null ? 120 : (int) Math.min(Integer.MAX_VALUE, value.toSeconds());
    }

    ChatBot.Limits limits() {
        return new ChatBot.Limits(maxAccountsPerChat, linkCodeMinutes, loginTimeoutSeconds);
    }
}
