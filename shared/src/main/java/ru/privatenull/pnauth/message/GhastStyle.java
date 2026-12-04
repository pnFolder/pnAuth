package ru.privatenull.pnauth.message;

import java.util.List;
import java.util.Map;
import java.util.Locale;

/**
 * Как выглядит гаст рядом с карточками: {@code ghast:} в {@code config.yml → interface}.
 *
 * @param enabled false — карточки идут без рисунка
 * @param shape   строки рисунка: X — тело, e — глаза и рот, точка — пустота
 * @param body    цвета тела по строкам; если строк больше, цвета идут по кругу
 * @param empty   цвет пустых клеток (это тоже блоки, чтобы текст стоял ровным столбцом)
 * @param faces   цвет глаз и рта: idle, success, error, urgent
 */
public record GhastStyle(boolean enabled, List<String> shape, List<String> body, String empty, Map<String, String> faces) {
    public static final GhastStyle DEFAULT = new GhastStyle(true,
        List.of("XXXXXXXX", "XXXXXXXX", "XeeXXeeX", "XXXXXXXX", "XXXeeXXX", "XXXXXXXX", ".X.XX.X.", "X.X.X.X."),
        List.of("#FFFFFF", "#FBFBFB", "#F5F5F6", "#EEEEEF", "#E6E6E8", "#DDDDE0", "#D2D2D6", "#C4C4C9"),
        "#1A1C22",
        Map.of("idle", "#55555C", "success", "#67E8F9", "error", "#E5484D", "urgent", "#F0A020"));

    public GhastStyle {
        shape = shape == null || shape.isEmpty() ? DEFAULT_SHAPE() : List.copyOf(shape);
        body = body == null || body.isEmpty() ? List.of("#FFFFFF") : List.copyOf(body);
        empty = empty == null || empty.isBlank() ? "#1A1C22" : empty;
        faces = faces == null ? Map.of() : Map.copyOf(faces);
    }

    private static List<String> DEFAULT_SHAPE() {
        return List.of("XXXXXXXX", "XXXXXXXX", "XeeXXeeX", "XXXXXXXX", "XXXeeXXX", "XXXXXXXX", ".X.XX.X.", "X.X.X.X.");
    }

    String face(GhastCard.Mood mood) {
        return faces.getOrDefault(mood.name().toLowerCase(Locale.ROOT), "#55555C");
    }
}
