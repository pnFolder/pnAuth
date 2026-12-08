package ru.privatenull.pnauth.message;

import ru.privatenull.pnauth.config.Config;

/**
 * Короткая запись строки справки в текстах: {@code /pnauth info <игрок> — всё об аккаунте}.
 * Нажатие и подсказка при наведении добавляются здесь, чтобы не писать их в файле.
 */
final class HelpLine {
    private static final String SEPARATOR = " — ";

    private HelpLine() {
    }

    static String expand(String line) {
        int split = line.indexOf(SEPARATOR);
        if (!line.startsWith("/") || split < 0) {
            return line;
        }
        String usage = line.substring(0, split).trim();
        String description = line.substring(split + SEPARATOR.length()).trim();
        // Команда — слова до первого аргумента <...> или [...].
        int start = usage.length();
        for (char mark : new char[] {'<', '['}) {
            int found = usage.indexOf(" " + mark);
            if (found >= 0) {
                start = Math.min(start, found);
            }
        }
        String command = usage.substring(0, start);
        String arguments = usage.substring(start).trim();
        boolean english = "en".equalsIgnoreCase(Config.MAIN.LOCALE);
        String footer = "<gradient:#FFB347:#FF772A>" + (english ? "LMB" : "ЛКМ") + "</gradient>  <color:#FFFFFF>"
            + (english ? "Insert into chat" : "Вставить в чат") + "</color>";
        return "  <color:#FFB347>▸</color> <click:suggest_command:'" + command + (arguments.startsWith("<") ? " " : "")
            + "'><hover:show_text:' <color:#FFC27A><bold>" + command + "</bold></color><newline><newline> <color:#C2CBD3>"
            + description.replace("'", "\'") + "</color><newline><newline> " + footer + "'><color:#FFC27A><underlined>"
            + command + "</underlined></color>" + (arguments.isEmpty() ? "" : " <color:#69747E>" + arguments + "</color>")
            + "</hover></click>  <color:#C2CBD3>" + description + "</color>";
    }
}
