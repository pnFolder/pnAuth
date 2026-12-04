package ru.privatenull.pnauth.message;

import java.util.ArrayList;
import java.util.List;

/**
 * Рисует гаста из блоков слева от текста карточки.
 * Тексты лежат в texts/, а форма и цвета гаста — в config.yml → interface ({@link GhastStyle}).
 */
public final class GhastCard {
    /** Состояние карточки: меняется только цвет глаз и рта гаста. */
    public enum Mood {
        IDLE,
        SUCCESS,
        ERROR,
        URGENT
    }

    /** Так начинаются строки-подписи карточки (цвет SOFT из AuthMessagesYamlConfig). */
    private static final String LABEL = " <color:#C2CBD3>";

    private GhastCard() {
    }

    /** Полный вид: текст рядом с гастом, кнопка вида в последней строке. */
    static String full(GhastStyle style, Mood mood, String body, String viewButton) {
        List<String> text = new ArrayList<>(List.of(body.split("\n", -1)));
        // Свой длинный текст не помещается рядом с гастом: показываем без рисунка, а не растягиваем его.
        if (text.size() >= style.shape().size()) {
            return compact(mood, body, viewButton);
        }
        while (text.size() < style.shape().size() - 1) {
            text.add("");
        }
        text.add(viewButton);
        StringBuilder card = new StringBuilder("\n");
        for (int row = 0; row < text.size(); row++) {
            card.append("  ").append(pixels(style, row, mood));
            if (!text.get(row).isEmpty()) {
                card.append("   ").append(text.get(row));
            }
            card.append('\n');
        }
        return card.toString();
    }

    /** Краткий вид для маленького чата: заголовок, значения «↳» и кнопка, без подписей и пустых строк. */
    static String compact(Mood mood, String body, String viewButton) {
        List<String> lines = new ArrayList<>();
        for (String line : body.split("\n")) {
            if (!line.isEmpty() && (lines.isEmpty() || !line.startsWith(LABEL))) {
                lines.add(line);
            }
        }
        // Кнопка вида встаёт рядом с действием карточки, а без действия — отдельной строкой.
        int last = lines.size() - 1;
        if (last > 0 && lines.get(last).contains("<click:")) {
            lines.set(last, lines.get(last) + "    " + viewButton);
        } else {
            lines.add(viewButton.startsWith(" ") ? viewButton : " " + viewButton);
        }
        StringBuilder card = new StringBuilder("\n");
        for (String line : lines) {
            card.append(' ').append(line).append('\n');
        }
        return card.toString();
    }

    private static String pixels(GhastStyle style, int row, Mood mood) {
        // Текст может быть на строку длиннее рисунка из одной-двух строк: тогда повторяется последняя.
        String mask = style.shape().get(Math.min(row, style.shape().size() - 1));
        StringBuilder result = new StringBuilder();
        for (int start = 0, i = 1; i <= mask.length(); i++) {
            if (i == mask.length() || mask.charAt(i) != mask.charAt(start)) {
                String color = switch (mask.charAt(start)) {
                    case 'X' -> style.body().get(row % style.body().size());
                    case 'e' -> style.face(mood);
                    default -> style.empty();
                };
                result.append("<color:").append(color).append('>')
                    .append("█".repeat(i - start)).append("</color>");
                start = i;
            }
        }
        return result.toString();
    }
}
