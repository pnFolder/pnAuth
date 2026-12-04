package ru.privatenull.pnauth.config;

import ru.privatenull.pnauth.config.MessageSections.Problem;
import ru.privatenull.pnauth.config.MessageSections.Step;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Цвета и оформление встроенных текстов. */
final class MessageStyle {
    private MessageStyle() {
    }

    /*
     * Палитра pnCases: белые заголовки, серые подписи, «↳» с мятным значением,
     * кнопки «ЛКМ» с тёплым градиентом. Ошибки красные, предупреждения оранжевые.
     */
    static final String BRAND_FROM = "#FFB347";
    static final String BRAND_TO = "#FF772A";
    static final String ACCENT = "#FFB347";
    static final String TEXT = "#FFFFFF";
    /** Цвет подписей; GhastCard по нему узнаёт строки-подписи и прячет их в кратком виде. */
    static final String SOFT = "#C2CBD3";
    static final String SOFT_DIM = "#69747E";
    static final String VALUE = "#A7F3D0";
    static final String COMMAND = "#FFC27A";
    static final String NAME = "#A7F3D0";
    static final String OK = "#9EFC65";
    static final String OK_TO = "#A7F3D0";
    static final String ERROR = "#FF8A8A";
    static final String ERROR_TO = "#EB4646";
    static final String WARN = "#FFB347";
    static final String WARN_TO = "#FF772A";

    /** Подписи кнопок и подсказок при наведении для одного языка. */
    record Lang(String insert, String copy) {
    }

    /** Три кадра с бегущими точками; точки встают внутрь цвета строки. */
    static List<String> dots(String text) {
        int end = text.endsWith(">") && text.lastIndexOf("</") >= 0 ? text.lastIndexOf("</") : text.length();
        return Stream.of(".", "..", "...")
                .map(dot -> text.substring(0, end) + dot + text.substring(end))
                .toList();
    }

    /** Кадры перелива для title проверки пароля. */
    static List<String> shimmer(String text) {
        return IntStream.range(0, 10)
                .mapToObj(i -> "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:" + (i - 5) / 5.0 + "><bold>" + text + "</bold></gradient>")
                .toList();
    }

    static String c(String color, String text) {
        return "<color:" + color + ">" + text + "</color>";
    }

    static String grad(String from, String to, String text) {
        return "<gradient:" + from + ":" + to + ">" + text + "</gradient>";
    }

    static String line(String tone, String icon, String text) {
        return line(tone, icon, TEXT, text);
    }

    static String line(String tone, String icon, String color, String text) {
        return "  " + c(tone, icon) + "  " + c(color, text);
    }

    static String ok(String text) {
        return line(OK, "✔", "#EFFFF2", text);
    }

    static String err(String text) {
        return line(ERROR, "✖", "#FFEDED", text);
    }

    static String warn(String text) {
        return line(WARN, "⚠", "#FFF4E3", text);
    }

    static String info(String text) {
        return line(ACCENT, "✦", text);
    }

    /** Значение в тексте: игрок, число, название. */
    static String v(String text) {
        return c(VALUE, text);
    }

    /** Стрелка между сообщением и тем, что с ним делать. */
    static String arrow() {
        return " " + c(SOFT_DIM, "↳") + " ";
    }

    /** Жирный заголовок с градиентом. */
    static String heading(String text) {
        return grad(BRAND_FROM, BRAND_TO, "<bold>" + text + "</bold>");
    }

    /** Клавиша мыши с тёплым градиентом, как в GUI pnCases. */
    static String mouse(String key) {
        return grad(BRAND_FROM, BRAND_TO, key);
    }

    /** Строка «ЛКМ  действие» внизу подсказки. */
    static String press(String key, String text) {
        return mouse(key) + "  " + c(TEXT, text);
    }

    /** Подсказка при наведении, как описание предмета: заголовок, подпись и клавиша внизу. */
    static String hoverCard(String color, String title, String description, String footer) {
        return " " + c(color, "<bold>" + title + "</bold>") + "<newline><newline> " + c(SOFT, description)
                + "<newline><newline> " + footer;
    }

    /** Команда, которую можно нажать: вставляется в чат, при наведении показывает подсказку. */
    static String cmd(String command, String args, String suggest, String description, Lang l) {
        String body = c(COMMAND, "<underlined>" + command + "</underlined>")
                + (args.isEmpty() ? "" : " " + c(SOFT_DIM, args));
        return "<click:suggest_command:'" + suggest + "'><hover:show_text:'"
                + hoverCard(COMMAND, command, description, l.insert()) + "'>" + body + "</hover></click>";
    }

    /** Значение, которое копируется по нажатию. */
    static String copy(String value, String color, String title, Lang l) {
        return "<click:copy_to_clipboard:'" + value + "'><hover:show_text:'"
                + hoverCard(color, title, value, l.copy())
                + "'>" + c(color, "<underlined>" + value + "</underlined>") + "</hover></click>";
    }

    static String usage(String label, String command) {
        return info(c(SOFT, label) + " " + command);
    }

    static String helpHeader(String title, String subtitle) {
        return "\n  " + heading(title) + "  " + c(SOFT_DIM, subtitle);
    }

    static String helpLine(String command, String args, String description, String suggest, Lang l) {
        return "  " + c(ACCENT, "▸") + " " + cmd(command, args, suggest, description, l)
                + "  " + c(SOFT, description);
    }

    static String status(String label, String color, String state) {
        return line(color, "✦", c(SOFT, label) + arrow() + c(color, "<bold>" + state + "</bold>"));
    }

    /** Экран кика: крупный заголовок в цвете состояния, текст и тихая подсказка. */
    static String screen(String from, String to, String title, String body, String hint) {
        return grad(from, to, "<bold>" + title + "</bold>") + "\n\n"
                + c(TEXT, body) + "\n\n\n"
                + c(SOFT_DIM, hint);
    }

    static String kickCard(String title, String body, String hint) {
        return screen(ERROR, ERROR_TO, title, body, hint);
    }

    /** Кнопка карточки «ЛКМ  действие»: вставляет команду в чат. */
    static String action(String key, String insert, String command, String label, String description) {
        return "<click:suggest_command:'" + command + "'><hover:show_text:'"
                + hoverCard(TEXT, label, description, press(key, insert)) + "'> "
                + press(key, label) + "</hover></click>";
    }

    /** Кнопка карточки «ЛКМ  действие» с любым действием: run_command, open_url... */
    static String button(String click, String key, String footer, String value, String label, String description) {
        return "<click:" + click + ":'" + value + "'><hover:show_text:'"
                + hoverCard(TEXT, label, description, press(key, footer)) + "'> "
                + press(key, label) + "</hover></click>";
    }

    /** Подчёркнутая команда внутри строки, выполняется по нажатию. */
    static String inline(String command, String label, String description, String footer) {
        return "<click:run_command:'" + command + "'><hover:show_text:'" + hoverCard(TEXT, label, description, footer)
                + "'>" + c(COMMAND, "<underlined>" + label + "</underlined>") + "</hover></click>";
    }

    /** Сообщение в две строки: цветной заголовок и пояснение под ним. */
    static String note(String from, String to, String title, String hint) {
        return "  " + c(from, "●") + "  " + grad(from, to, "<bold>" + title + "</bold>")
                + "\n     " + c(SOFT_DIM, "↳ ") + c(SOFT, hint);
    }

    /** Кнопка в чате: «[ Подпись ]», при наведении — карточка с описанием и клавишей. */
    static String pill(String click, String value, String color, String label, String hover) {
        boolean ru = hover.codePoints().anyMatch(ch -> ch >= 0x0400 && ch <= 0x04FF)
                || label.codePoints().anyMatch(ch -> ch >= 0x0400 && ch <= 0x04FF);
        String verb = switch (click) {
            case "open_url" -> ru ? "открыть" : "open";
            case "copy_to_clipboard" -> ru ? "скопировать" : "copy";
            case "suggest_command" -> ru ? "вставить в чат" : "put into chat";
            default -> ru ? "нажать" : "click";
        };
        return "<click:" + click + ":'" + value + "'><hover:show_text:'"
                + hoverCard(color, label, hover, press(ru ? "ЛКМ" : "LMB", verb)) + "'>"
                + c(SOFT_DIM, "[ ") + c(color, label) + c(SOFT_DIM, " ]") + "</hover></click>";
    }

    /** Переключатель вида карточек. */
    static String link(String label, String description, String footer) {
        return "<click:run_command:'/pnauthmenu view'><hover:show_text:'" + hoverCard(TEXT, label, description, footer)
                + "'>" + c(SOFT, "<underlined>" + label + "</underlined>") + "</hover></click>";
    }

    /** Строка админской сводки: «  Подпись ↳ значение». */
    static String row(String label, String value) {
        return "  " + c(SOFT, label) + arrow() + value;
    }

    /** Подчёркнутая команда внутри строки, вставляется в чат по нажатию. */
    static String suggestLink(String command, String label, String description, String footer) {
        return "<click:suggest_command:'" + command + "'><hover:show_text:'" + hoverCard(TEXT, label, description, footer)
                + "'>" + c(COMMAND, "<underlined>" + label + "</underlined>") + "</hover></click>";
    }

    /** Подпись строки карточки. */
    static String lbl(String text) {
        return " " + c(SOFT, text);
    }

    /** Значение под подписью. */
    static String val(String text) {
        return " " + c(SOFT_DIM, "↳ ") + c(VALUE, text);
    }

    static String title(String color, String text) {
        return " " + c(color, "<bold>" + text + "</bold>");
    }

    /** Строки карточки; гаста слева пририсовывает GhastCard. */
    /** Значение под точками: видно только при наведении (чтобы не светить на стриме и скриншотах). */
    static String secret(String mask, String title, String value) {
        return "<hover:show_text:' " + c(SOFT, title) + "<newline><newline> " + c(VALUE, value) + "'>"
                + c(SOFT_DIM, mask) + "</hover>";
    }

    static String cardText(String... lines) {
        return String.join("\n", lines);
    }

    static void problem(Problem problem, String text, String advice) {
        problem.text = text;
        problem.advice = advice;
    }

    static void problem(Map<String, Object> m, String key, Problem problem) {
        m.put("steps.error." + key + ".text", problem.text);
        m.put("steps.error." + key + ".advice", problem.advice);
    }

    static void step(Step step, String name, String done, String shortName, String hint, String hintCommand) {
        step.name = name;
        step.done = done;
        step.shortName = shortName;
        step.hint = hint;
        step.hintCommand = hintCommand;
    }

    static String passwordHover(String label, String revealTitle, String warning) {
        return "<hover:show_text:' " + c(TEXT, "<bold>" + revealTitle + "</bold>") + "<newline><newline> "
                + c(SOFT_DIM, "↳ ") + c(VALUE, "<bold>{password}</bold>") + "<newline><newline> " + c(WARN, warning) + "'>"
                + c(VALUE, "<underlined>" + label + "</underlined>") + "</hover>";
    }
}
