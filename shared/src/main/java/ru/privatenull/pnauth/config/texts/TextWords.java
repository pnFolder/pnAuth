package ru.privatenull.pnauth.config.texts;

import static ru.privatenull.pnauth.config.texts.MessageStyle.*;

/** Общие слова кнопок и подсказок для встроенных текстов. */
final class TextWords {
    static final Lang RU_WORDS = new Lang(press("ЛКМ", "Вставить в чат"), press("ЛКМ", "Скопировать"));
    static final String RU_USAGE = "Использование:";
    static final Lang EN_WORDS = new Lang(press("LMB", "Insert into chat"), press("LMB", "Copy"));
    static final String EN_USAGE = "Usage:";
    static final String EN_ADMIN = "Account management";

    private TextWords() {
    }
}
