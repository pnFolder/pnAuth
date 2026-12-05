package ru.privatenull.pnauth.verification.bot;

import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ConfigLines;

/** Файл {@code messengers/telegram.yml}, {@code messengers/vk.yml} или {@code messengers/discord.yml}: тексты бота и кнопки. */
@ConfigComment({
    "pnAuth: тексты бота и подписи кнопок. Настройки бота — в messengers/common.yml.",
    "{service} — название мессенджера, {command} — команда привязки, {player} — ник.",
    "Разметка: Telegram — HTML (<b>, <i>, <code>, <tg-spoiler>); Discord — Markdown (**жирный**, `код`, ||спойлер||);",
    "VK — без разметки. Кнопки в VK не длиннее 40 символов.",
})
public class BotTextsFile {
    public BotTexts messages = BotTexts.forLocale("ru", Markup.PLAIN);

    public BotButtons buttons = new BotButtons();

    public static BotTextsFile forLocale(String locale, Markup markup, String openHint) {
        BotTextsFile file = new BotTextsFile();
        file.messages = BotTexts.forLocale(locale, markup);
        if (openHint != null) {
            file.messages.openHint = ConfigLines.of(openHint);
        }
        file.buttons = BotButtons.forLocale(locale);
        return file;
    }
}
