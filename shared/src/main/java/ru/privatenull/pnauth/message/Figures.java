package ru.privatenull.pnauth.message;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;

/**
 * Все фигуры, которые стоят рядом с карточкой входа, и правила, какую из них показать. Чтобы добавить свою,
 * допишите одну строку в {@link #ALL}: 10 строк по 9 клеток.
 *
 * <p>В рисунке: {@code X} — тело, {@code e} — деталь, цвет которой говорит о состоянии (глаза: ошибка — красные,
 * вы в игре — голубые), точка — пустота.
 *
 * <p>Что писать в {@code config.yml → interface.figure}:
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

    public static final List<Figure> ALL = List.of(
        // Minecraft
        figure(GHAST, "Гаст", "Ghast", "#FFFFFF", "#C4C4C9",
            "XXXXXXXXX", "XXXXXXXXX", "XXXXXXXXX", "XeeXXXeeX", "XXXXXXXXX",
            "XXXXXXXXX", "XXXeeeXXX", "XXXXXXXXX", ".X.X.X.X.", "X.X.X.X.X"),
        figure("creeper", "Крипер", "Creeper", "#A7F070", "#2E9E52",
            "XXXXXXXXX", "XXXXXXXXX", "XeeXXXeeX", "XeeXXXeeX", "XXXeeeXXX",
            "XXeeeeeXX", "XXeeeeeXX", "XXeXXXeXX", "XXXXXXXXX", "XXXXXXXXX"),
        figure("enderman", "Эндермен", "Enderman", "#C792FF", "#5B2A9E",
            ".XXXXXXX.", "XXXXXXXXX", "XXXXXXXXX", "XXXXXXXXX", "eeeXXXeee",
            "XXXXXXXXX", "XXXXXXXXX", "XXXXXXXXX", "XXXXXXXXX", ".XXXXXXX."),
        figure("slime", "Слизень", "Slime", "#B6F58A", "#3FAF63",
            ".........", "XXXXXXXXX", "XXXXXXXXX", "XeeXXXeeX", "XeeXXXeeX",
            "XXXXXXXXX", "XXXXXeXXX", "XXXXXXXXX", "XXXXXXXXX", "........."),
        figure("skeleton", "Череп", "Skull", "#FFFFFF", "#A9B4D6",
            "..XXXXX..", ".XXXXXXX.", "XXXXXXXXX", "XeeXXXeeX", "XeeXXXeeX",
            "XXXXeXXXX", ".XXXXXXX.", "..XXXXX..", "..X.X.X..", "..X.X.X.."),
        figure("wolf", "Волк", "Wolf", "#F1F3F7", "#8D97AD",
            "XX.....XX", "XXX...XXX", "XXXXXXXXX", "XXXXXXXXX", "XeXXXXXeX",
            "XXXXXXXXX", ".XX...XX.", "..X.e.X..", "..XXXXX..", "...XXX..."),
        figure("pumpkin", "Тыква", "Pumpkin", "#FFC15A", "#E8661B",
            "....X....", "...XX....", ".XXXXXXX.", "XXXXXXXXX", "XeeXXXeeX",
            "XXeXXXeXX", "XXXXXXXXX", "XeXeXeXeX", "XXeXeXeXX", ".XXXXXXX."),
        // Звери
        figure("cat", "Кот", "Cat", "#FFD08A", "#F0743A",
            "X.......X", "XX.....XX", "XXXXXXXXX", "XXXXXXXXX", "XeeXXXeeX",
            "XXXXXXXXX", "XXXXeXXXX", "XXXeXeXXX", ".XXXXXXX.", "..XXXXX.."),
        figure("fox", "Лиса", "Fox", "#FFB066", "#E5502B",
            "X.......X", "XX.....XX", "XXX...XXX", "XXXXXXXXX", "XXXXXXXXX",
            "XeXXXXXeX", "XXXXXXXXX", ".XXXXXXX.", "..XXeXX..", "...XXX..."),
        figure("owl", "Сова", "Owl", "#FFE7A8", "#C98A3C",
            "X.......X", "XXXXXXXXX", "X...X...X", "X.e.X.e.X", "X...X...X",
            "XXXXeXXXX", "XXXXXXXXX", "X.X.X.X.X", ".XXXXXXX.", "..X...X.."),
        figure("panda", "Панда", "Panda", "#FFFFFF", "#C9D0DE",
            "ee.....ee", "eeXXXXXee", ".XXXXXXX.", "XXXXXXXXX", "XeeXXXeeX",
            "XeeXXXeeX", "XXXXeXXXX", "XXXeXeXXX", ".XXXXXXX.", "..XXXXX.."),
        figure("penguin", "Пингвин", "Penguin", "#8FB7FF", "#3C5CB8",
            "...XXX...", "..XXXXX..", ".XeXXXeX.", ".XXXeXXX.", "XX.....XX",
            "XX.....XX", "XX.....XX", ".X.....X.", "..XXXXX..", "..ee.ee.."),
        figure("fish", "Рыбка", "Fish", "#9BE7FF", "#3C7CF0",
            ".........", "...XXX...", "..XXXXX.X", ".XeXXXXXX", "XXXXXXXX.",
            "XXXXXXXX.", ".XXXXXXXX", "..XXXXX.X", "...XXX...", "........."),
        figure("butterfly", "Бабочка", "Butterfly", "#7CF2D4", "#C48BFF",
            "..X...X..", "...X.X...", "XXX.e.XXX", "XXXXeXXXX", "XXXXeXXXX",
            ".XXXeXXX.", ".XXXeXXX.", "XXXXeXXXX", "XXX.e.XXX", "XX.....XX"),
        // Защита
        figure("lock", "Замок", "Lock", "#FFE89A", "#F59A23",
            "...XXX...", "..X...X..", "..X...X..", "..X...X..", "XXXXXXXXX",
            "XXXXXXXXX", "XXXeeeXXX", "XXXXeXXXX", "XXXXeXXXX", "XXXXXXXXX"),
        figure("key", "Ключ", "Key", "#FFF0A8", "#E8A422",
            "..XXXXX..", ".XX...XX.", ".X..e..X.", ".XX...XX.", "..XXXXX..",
            "....X....", "....X....", "....XXX..", "....X....", "....XX..."),
        figure("shield", "Щит", "Shield", "#A8D8FF", "#3F6FE0",
            "XXXXXXXXX", "XXXXXXXXX", "XXXXXXXeX", "XXXXXXeeX", "XeXXXeeXX",
            "XeeXeeXXX", ".XeeeXXX.", ".XXeXXXX.", "..XXXXX..", "....X...."),
        figure("sword", "Меч", "Sword", "#C9F4FF", "#3E8BF2",
            "......XXX", ".....XXXX", "....XXXX.", "...XXXX..", "e.XXXX...",
            ".eXXX....", "..eX.....", ".XXee....", "XX..e....", "X........"),
        figure("chest", "Сундук", "Chest", "#FFC980", "#B4642A",
            ".........", ".XXXXXXX.", "XXXXXXXXX", "XXXXXXXXX", ".........",
            "XXXeeeXXX", "XXXeXeXXX", "XXXXXXXXX", "XXXXXXXXX", "........."),
        figure("potion", "Зелье", "Potion", "#E7B8FF", "#8E3FE8",
            "...XXX...", "....X....", "...X.X...", "...X.X...", "..X...X..",
            ".X.....X.", "XeeeeeeeX", "XeeXeeeeX", "XeeeeeXeX", ".XXXXXXX."),
        // Награды
        figure("heart", "Сердце", "Heart", "#FF9DB0", "#E0245E",
            ".........", ".XX...XX.", "XeXX.XXXX", "XeXXXXXXX", "XXXXXXXXX",
            "XXXXXXXXX", ".XXXXXXX.", "..XXXXX..", "...XXX...", "....X...."),
        figure("star", "Звезда", "Star", "#FFF3A6", "#FFA51F",
            "....X....", "...XXX...", "...XXX...", "XXXXXXXXX", ".XXeXeXX.",
            "..XXXXX..", "..XXXXX..", ".XXXXXXX.", ".XXX.XXX.", "XX.....XX"),
        figure("crown", "Корона", "Crown", "#FFF1A0", "#EFA318",
            ".........", "....e....", "X...X...X", "XX.XXX.XX", "XXXXXXXXX",
            "XXXXXXXXX", "XeXXeXXeX", "XXXXXXXXX", ".........", "XXXXXXXXX"),
        figure("gem", "Алмаз", "Diamond", "#C8FBFF", "#1FB5D6",
            ".........", "..XXXXX..", ".XeXXXXX.", "XeXXXXXXX", "XXXXXXXXX",
            ".XXXXXXX.", "..XXXXX..", "...XXX...", "....X....", "........."),
        figure("gift", "Подарок", "Gift", "#FF9AA8", "#D93A63",
            "..ee.ee..", ".e..e..e.", "..eeeee..", "XXXXeXXXX", "XXXXeXXXX",
            "eeeeeeeee", "XXXXeXXXX", "XXXXeXXXX", "XXXXeXXXX", "XXXXeXXXX"),
        // Небо и природа
        figure("sun", "Солнце", "Sun", "#FFF6A8", "#FF9A1F",
            "....X....", ".X..X..X.", "..XXXXX..", "..XeXeX..", "XXXXXXXXX",
            "..XXXXX..", "..XeeeX..", "..XXXXX..", ".X..X..X.", "....X...."),
        figure("moon", "Луна", "Moon", "#FFF8D6", "#9AA6E8",
            "...XXXX..", ".XXXX....", ".XXX...e.", "XXX......", "XeX......",
            "XXX......", "XXXX.....", ".XXXX...X", ".XXXXXXX.", "...XXXX.."),
        figure("snowflake", "Снежинка", "Snowflake", "#EAFBFF", "#6FB4FF",
            "....X....", "..X.X.X..", ".X.XXX.X.", "..X.X.X..", "XXXXeXXXX",
            "XXXXeXXXX", "..X.X.X..", ".X.XXX.X.", "..X.X.X..", "....X...."),
        figure("flame", "Огонь", "Flame", "#FFE15A", "#F0401F",
            "....X....", "...XX....", "...XXX.X.", ".X.XXXXX.", ".XXXXXXXX",
            "XXXXeXXXX", "XXXeeeXXX", "XXeeeeeXX", ".XeeeeeX.", "..XXXXX.."),
        figure("lightning", "Молния", "Lightning", "#FFF89C", "#FFB300",
            ".....XXX.", "....XXX..", "...XXX...", "..XXX....", ".XXXXXXX.",
            "....XXX..", "...XXX...", "..XX.....", ".XX......", ".e......."),
        figure("flower", "Цветок", "Flower", "#FFB1D0", "#D946A0",
            "...XXX...", ".XXXXXXX.", "XXXeeeXXX", "XXXeeeXXX", ".XXXXXXX.",
            "...XXX...", "....X....", ".XX.X.XX.", "..XXXXX..", "....X...."),
        figure("mushroom", "Гриб", "Mushroom", "#FF8A80", "#C62F45",
            "...XXX...", ".XXeXXXX.", "XXXXXXeXX", "XeXXXXXXX", "XXXXeXXXX",
            "XXXXXXXXX", "...eee...", "...eee...", "..eeeee..", "........."),
        figure("tree", "Ёлка", "Pine", "#9DF58F", "#1F8F55",
            "....e....", "...XXX...", "..XXeXX..", "...XXX...", "..XXXXX..",
            ".XeXXXXX.", "..XXXXX..", ".XXXXXeX.", "XXXXXXXXX", "....X...."),
        // Техника
        figure("rocket", "Ракета", "Rocket", "#FFD3A0", "#EE5A3C",
            "....X....", "...XXX...", "..XXXXX..", "..XeeeX..", "..XeeeX..",
            "..XXXXX..", ".XXXXXXX.", "XXXXXXXXX", "XX.eee.XX", "....e...."),
        figure("robot", "Робот", "Robot", "#D4E4F7", "#6C84AE",
            "....e....", "....X....", ".XXXXXXX.", "XX.....XX", "XX.e.e.XX",
            "XX.....XX", ".XXXXXXX.", "..XeeeX..", ".XXXXXXX.", ".XX...XX."),
        figure("invader", "Пришелец", "Invader", "#8CFFC8", "#2BB58A",
            ".........", "..X...X..", "...X.X...", "..XXXXX..", ".XXeXeXX.",
            "XXXXXXXXX", "X.XXXXX.X", "X.X...X.X", "...X.X...", "........."));

    private Figures() {
    }

    private static Figure figure(String id, String name, String nameEn, String top, String bottom, String... shape) {
        return new Figure(id, name, nameEn, top, bottom, List.of(shape));
    }

    /** Фигура по id; {@code null}, если такой нет. */
    public static Figure find(String id) {
        if (id == null) {
            return null;
        }
        String wanted = id.trim().toLowerCase(Locale.ROOT);
        return ALL.stream().filter(figure -> figure.id().equals(wanted)).findFirst().orElse(null);
    }

    /**
     * Какую фигуру показать игроку по правилу из настроек. Неизвестное правило — гаст.
     *
     * @param login случайное число, взятое на этот вход: пока игрок входит, фигура не меняется
     */
    public static Figure pick(String rule, String player, UUID playerId, long login, LocalDate today) {
        String value = rule == null ? "" : rule.trim().toLowerCase(Locale.ROOT);
        List<Figure> pool = switch (value) {
            case "random", "player", "daily" -> ALL;
            case "season" -> season(today);
            default -> listed(value);
        };
        if (pool.isEmpty()) {
            return ALL.get(0);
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

    private static List<Figure> season(LocalDate today) {
        return listed(switch (today.getMonthValue()) {
            case 12, 1, 2 -> "snowflake,tree,gift,penguin";
            case 3, 4, 5 -> "flower,butterfly,mushroom,heart";
            case 6, 7, 8 -> "sun,fish,slime,flame";
            default -> "pumpkin,owl,fox,moon";
        });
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
