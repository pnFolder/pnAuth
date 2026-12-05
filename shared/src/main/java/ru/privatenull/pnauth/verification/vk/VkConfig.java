package ru.privatenull.pnauth.verification.vk;

import ru.privatenull.pnauth.config.files.MessengersFile;
import ru.privatenull.pnauth.verification.bot.BotButtons;
import ru.privatenull.pnauth.verification.bot.BotTexts;
import ru.privatenull.pnauth.verification.bot.BotTextsFile;
import ru.privatenull.pnauth.verification.bot.ChatBot;
import ru.privatenull.pnauth.verification.bot.Markup;
import java.time.Duration;

/** Настройки бота из {@code messengers/common.yml → vk} вместе с текстами из {@code messengers/vk.yml}. */
public class VkConfig {
    public boolean enabled = false;
    public String token = "";
    public String apiUrl = "";
    public int maxAccountsPerChat = 10;
    public int linkCodeMinutes = 5;
    public int loginTimeoutSeconds = 120;
    public long groupId = 0;
    public String apiVersion = "5.199";
    public BotTexts texts = BotTexts.forLocale("ru", Markup.PLAIN);
    public BotButtons buttons = new BotButtons();

    /** Тексты и кнопки по умолчанию для {@code messengers/vk.yml}. */
    public static BotTextsFile defaultTexts(String locale) {
        return BotTextsFile.forLocale(locale, Markup.PLAIN, null);
    }

    /** Настройки по умолчанию и встроенные тексты на языке {@code locale}. */
    public static VkConfig forLocale(String locale) {
        return of(new MessengersFile().VK, defaultTexts(locale));
    }

    public static VkConfig of(MessengersFile.Vk settings, BotTextsFile texts) {
        VkConfig config = new VkConfig();
        MessengersFile.Vk value = settings != null ? settings : new MessengersFile.Vk();
        config.enabled = value.ENABLED;
        config.token = value.TOKEN;
        config.apiUrl = value.API_URL;
        config.maxAccountsPerChat = value.MAX_ACCOUNTS;
        config.linkCodeMinutes = minutes(value.CODE_LIFETIME);
        config.loginTimeoutSeconds = seconds(value.LOGIN_TIMEOUT);
        config.groupId = value.GROUP_ID;
        config.apiVersion = value.API_VERSION;
        BotTextsFile file = texts != null ? texts : new BotTextsFile();
        config.texts = file.messages != null ? file.messages : BotTexts.forLocale("ru", Markup.PLAIN);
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
