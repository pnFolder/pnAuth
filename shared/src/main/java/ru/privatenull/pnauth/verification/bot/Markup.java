package ru.privatenull.pnauth.verification.bot;

/**
 * Разметка сообщений бота. Встроенные тексты написаны в HTML Telegram ({@code <b>}, {@code <i>}, {@code <code>},
 * {@code <tg-spoiler>}); для других мессенджеров они переводятся в их разметку.
 */
public enum Markup {
    /** Telegram: HTML как есть. */
    HTML {
        @Override
        public String convert(String text) {
            return text;
        }

        @Override
        public String escape(String value) {
            return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        }
    },
    /** Discord: Markdown. */
    MARKDOWN {
        @Override
        public String convert(String text) {
            return text
                .replace("<b>", "**").replace("</b>", "**")
                .replace("<i>", "*").replace("</i>", "*")
                .replace("<code>", "`").replace("</code>", "`")
                .replace("<tg-spoiler>", "||").replace("</tg-spoiler>", "||")
                .replace("<blockquote>", "").replace("</blockquote>", "");
        }

        @Override
        public String escape(String value) {
            return value.replaceAll("([\\\\*_`~|>])", "\\\\$1");
        }
    },
    /** VK: без разметки, теги просто убираются. */
    PLAIN {
        @Override
        public String convert(String text) {
            return text.replaceAll("</?(b|i|code|tg-spoiler|blockquote)>", "");
        }

        @Override
        public String escape(String value) {
            return value;
        }
    };

    /** Переводит встроенный текст в разметку мессенджера. */
    public abstract String convert(String text);

    /** Экранирует подставляемое значение (ник, IP), чтобы оно не сломало разметку. */
    public abstract String escape(String value);
}
