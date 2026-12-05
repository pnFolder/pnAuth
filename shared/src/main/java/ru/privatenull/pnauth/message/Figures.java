package ru.privatenull.pnauth.message;

import java.util.Arrays;
import ru.privatenull.pnauth.config.files.FiguresFile;
import ru.privatenull.pnauth.config.Config;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;

/**
 * Какую фигуру поставить рядом с карточкой входа. Сами фигуры лежат в {@code login/screen.yml} ({@link FiguresFile}).
 *
 * <p>Что писать в {@code config.yml → interface.steps.figure}:
 * <ul>
 *   <li>{@code random} — новая на каждый вход;</li>
 *   <li>{@code player} — у каждого ника своя и всегда одна;</li>
 *   <li>{@code daily} — одна на всех, меняется каждый день;</li>
 *   <li>{@code season} — случайная по времени года;</li>
 *   <li>{@code ghast} — всегда эта (любой id из списка);</li>
 *   <li>{@code ghast, cat, fox} — случайная из перечисленных.</li>
 * </ul>
 * Посмотреть все в игре: {@code /pnauth figures}.
 */
public final class Figures {
    /**
     * Одна фигура.
     *
     * @param top    цвет верхней строки
     * @param bottom цвет нижней строки, между ними плавный переход
     */
    public record Figure(String id, String name, String nameEn, String top, String bottom, List<String> shape) {
        /** Цвета тела по строкам, сверху вниз. */
        List<String> colors() {
            List<String> result = new ArrayList<>(shape.size());
            for (int row = 0; row < shape.size(); row++) {
                result.add(mix(top, bottom, shape.size() == 1 ? 0 : (double) row / (shape.size() - 1)));
            }
            return result;
        }

        /** Оформление этой фигуры; пустой цвет и цвета глаз берутся из настроек гаста. */
        GhastStyle style(GhastStyle base) {
            // Гаст остаётся таким, каким его настроили в config.yml.
            if (id.equals(GHAST) && !base.shape().equals(GhastStyle.DEFAULT.shape())) {
                return base;
            }
            boolean ownColors = id.equals(GHAST) && !base.body().equals(GhastStyle.DEFAULT.body());
            return new GhastStyle(base.enabled(), shape, ownColors ? base.body() : colors(), base.empty(), base.faces());
        }
    }

    public static final String GHAST = "ghast";

    /** Все фигуры из {@code login/screen.yml}, в том числе выключенные. */
    public static List<Figure> all() {
        return Config.FIGURES.FIGURES.entrySet().stream().map(entry -> figure(entry.getKey(), entry.getValue())).toList();
    }

    /** Те, что участвуют в случайном выборе. */
    private static List<Figure> enabled() {
        return Config.FIGURES.FIGURES.entrySet().stream().filter(entry -> entry.getValue().ENABLED)
            .map(entry -> figure(entry.getKey(), entry.getValue())).toList();
    }

    /** Названия из правила, для которых нет фигуры: опечатка или удалённая из файла. */
    public static List<String> unknown(String rule) {
        String value = rule == null ? "" : rule.trim().toLowerCase(Locale.ROOT);
        if (FiguresFile.RULES.contains(value)) {
            return List.of();
        }
        return Arrays.stream(value.split(",")).map(String::trim).filter(id -> !id.isEmpty() && find(id) == null).toList();
    }

    private Figures() {
    }

    private static Figure figure(String id, FiguresFile.Figure source) {
        return new Figure(id, source.NAME, source.NAME_EN, source.TOP_COLOR, source.BOTTOM_COLOR, List.copyOf(source.SHAPE));
    }

    /** Фигура по id; {@code null}, если такой нет. */
    public static Figure find(String id) {
        if (id == null) {
            return null;
        }
        String wanted = id.trim().toLowerCase(Locale.ROOT);
        return all().stream().filter(figure -> figure.id().equals(wanted)).findFirst().orElse(null);
    }

    /**
     * Какую фигуру показать игроку по правилу из настроек. Неизвестное правило — гаст.
     *
     * @param login случайное число, взятое на этот вход: пока игрок входит, фигура не меняется
     */
    public static Figure pick(String rule, String player, UUID playerId, long login, LocalDate today) {
        String value = rule == null ? "" : rule.trim().toLowerCase(Locale.ROOT);
        List<Figure> pool = switch (value) {
            case "random", "player", "daily" -> enabled();
            case "season" -> season(today).stream().filter(Figures::isEnabled).toList();
            default -> listed(value);
        };
        if (pool.isEmpty()) {
            Figure ghast = find(GHAST);
            return ghast != null ? ghast : enabled().get(0);
        }
        long seed = switch (value) {
            case "player" -> player == null || player.isBlank()
                ? playerId.hashCode() : player.toLowerCase(Locale.ROOT).hashCode();
            case "daily" -> today.toEpochDay();
            default -> login ^ playerId.hashCode();
        };
        // Перемешиваем: соседние числа не должны давать соседние фигуры.
        return pool.get(new Random(seed * 0x9E3779B97F4A7C15L).nextInt(pool.size()));
    }

    private static List<Figure> listed(String value) {
        List<Figure> result = new ArrayList<>();
        for (String id : value.split(",")) {
            Figure figure = find(id);
            if (figure != null) {
                result.add(figure);
            }
        }
        return result;
    }

    private static boolean isEnabled(Figure figure) {
        return Config.FIGURES.FIGURES.get(figure.id()).ENABLED;
    }

    private static List<Figure> season(LocalDate today) {
        FiguresFile.Seasons seasons = Config.FIGURES.SEASONS;
        List<String> ids = switch (today.getMonthValue()) {
            case 12, 1, 2 -> seasons.WINTER;
            case 3, 4, 5 -> seasons.SPRING;
            case 6, 7, 8 -> seasons.SUMMER;
            default -> seasons.AUTUMN;
        };
        return listed(String.join(",", ids));
    }

    private static String mix(String from, String to, double share) {
        int a = Integer.parseInt(from.substring(1), 16);
        int b = Integer.parseInt(to.substring(1), 16);
        int result = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int start = a >> shift & 0xFF;
            result |= (int) Math.round(start + ((b >> shift & 0xFF) - start) * share) << shift;
        }
        return String.format("#%06X", result);
    }
}
