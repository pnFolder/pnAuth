package ru.privatenull.pnauth.config.files;

import org.pnfolder.pnlibrary.api.config.ConfigComment;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Файл {@code login/screen.yml}: фигуры из блоков рядом с карточками в чате. */
@ConfigComment({
    "pnAuth: фигуры из блоков рядом с карточками входа. Можно править, выключать и добавлять свои.",
    "Какую показывать: config.yml → interface.steps.figure (random, player, daily, season, id или список id).",
    "Цвета глаз и пустых клеток: config.yml → interface.ghast. Посмотреть в игре: /pnauth figures.",
    "Изменили файл — выполните /auth reload.",
})
public class FiguresFile {
    /** Высота карточки в чате: выше фигура не поместится. */
    public static final int MAX_ROWS = 10;
    public static final int MAX_WIDTH = 16;
    /** Эти слова — правила выбора, фигуру так назвать нельзя. */
    public static final Set<String> RULES = Set.of("random", "player", "daily", "season");

    private static final Pattern ID = Pattern.compile("[a-z0-9_-]+");
    private static final Pattern COLOR = Pattern.compile("#[0-9A-Fa-f]{6}");

    @ConfigComment({
        "Фигуры по id. Своя — ещё один раздел с любым id латиницей.",
        "enabled: false — не выпадает случайно, но по своему id всё ещё работает.",
        "shape: строки одной длины, X — тело, e — глаза и детали, точка — пусто; не больше 10 строк по 16 клеток.",
    })
    public Map<String, Figure> FIGURES = defaults();

    @ConfigComment("Какие фигуры выпадают при figure: season.")
    public Seasons SEASONS = new Seasons();

    public static class Figure {
        @ConfigComment("Участвует в случайном выборе.")
        public boolean ENABLED = true;

        @ConfigComment("Название по-русски.")
        public String NAME = "";

        @ConfigComment("Название по-английски.")
        public String NAME_EN = "";

        @ConfigComment("Цвет верхней строки.")
        public String TOP_COLOR = "#FFFFFF";

        @ConfigComment("Цвет нижней строки, между ними плавный переход.")
        public String BOTTOM_COLOR = "#C4C4C9";

        @ConfigComment("Рисунок по строкам.")
        public List<String> SHAPE = new ArrayList<>();
    }

    public static class Seasons {
        @ConfigComment("Декабрь — февраль.")
        public List<String> WINTER = List.of("snowflake", "tree", "gift", "penguin");

        @ConfigComment("Март — май.")
        public List<String> SPRING = List.of("flower", "butterfly", "mushroom", "heart");

        @ConfigComment("Июнь — август.")
        public List<String> SUMMER = List.of("sun", "fish", "slime", "flame");

        @ConfigComment("Сентябрь — ноябрь.")
        public List<String> AUTUMN = List.of("pumpkin", "owl", "fox", "moon");
    }

    /** Приводит id к нижнему регистру и отклоняет то, что нельзя нарисовать. */
    public void check() {
        SEASONS = SEASONS == null ? new Seasons() : SEASONS;
        Map<String, Figure> checked = new LinkedHashMap<>();
        (FIGURES == null ? defaults() : FIGURES).forEach((key, figure) -> {
            String id = String.valueOf(key).trim().toLowerCase(Locale.ROOT);
            if (!ID.matcher(id).matches() || RULES.contains(id)) {
                throw broken(id, "id — латиница, цифры, - и _; нельзя random, player, daily, season");
            }
            if (figure == null) {
                throw broken(id, "раздел пуст");
            }
            check(id, figure);
            if (checked.put(id, figure) != null) {
                throw broken(id, "такой id уже есть");
            }
        });
        if (checked.values().stream().noneMatch(figure -> figure.ENABLED)) {
            throw new IllegalArgumentException(
                "login/screen.yml: все фигуры выключены. Чтобы убрать рисунок, поставьте config.yml → interface.ghast.enabled: false");
        }
        FIGURES = checked;
    }

    private static void check(String id, Figure figure) {
        figure.NAME = figure.NAME == null || figure.NAME.isBlank() ? id : figure.NAME;
        figure.NAME_EN = figure.NAME_EN == null || figure.NAME_EN.isBlank() ? figure.NAME : figure.NAME_EN;
        if (figure.TOP_COLOR == null || !COLOR.matcher(figure.TOP_COLOR).matches()
            || figure.BOTTOM_COLOR == null || !COLOR.matcher(figure.BOTTOM_COLOR).matches()) {
            throw broken(id, "цвета пишутся как #RRGGBB");
        }
        List<String> shape = figure.SHAPE;
        if (shape == null || shape.isEmpty() || shape.size() > MAX_ROWS) {
            throw broken(id, "в shape должно быть от 1 до " + MAX_ROWS + " строк");
        }
        for (String row : shape) {
            if (row == null || row.isEmpty() || row.length() > MAX_WIDTH || row.length() != shape.get(0).length()
                || !row.chars().allMatch(cell -> cell == 'X' || cell == 'e' || cell == '.')) {
                throw broken(id, "строки shape одной длины (до " + MAX_WIDTH + "), только X, e и точка: '" + row + "'");
            }
        }
    }

    private static IllegalArgumentException broken(String id, String reason) {
        return new IllegalArgumentException("login/screen.yml → figures." + id + ": " + reason);
    }

    private static Map<String, Figure> defaults() {
        Map<String, Figure> all = new LinkedHashMap<>();
        // Minecraft
        add(all, "ghast", "Гаст", "Ghast", "#FFFFFF", "#C4C4C9",
            "XXXXXXXXX", "XXXXXXXXX", "XXXXXXXXX", "XeeXXXeeX", "XXXXXXXXX",
            "XXXXXXXXX", "XXXeeeXXX", "XXXXXXXXX", ".X.X.X.X.", "X.X.X.X.X");
        add(all, "creeper", "Крипер", "Creeper", "#A7F070", "#2E9E52",
            "XXXXXXXXX", "XXXXXXXXX", "XeeXXXeeX", "XeeXXXeeX", "XXXeeeXXX",
            "XXeeeeeXX", "XXeeeeeXX", "XXeXXXeXX", "XXXXXXXXX", "XXXXXXXXX");
        add(all, "enderman", "Эндермен", "Enderman", "#C792FF", "#5B2A9E",
            ".XXXXXXX.", "XXXXXXXXX", "XXXXXXXXX", "XXXXXXXXX", "eeeXXXeee",
            "XXXXXXXXX", "XXXXXXXXX", "XXXXXXXXX", "XXXXXXXXX", ".XXXXXXX.");
        add(all, "slime", "Слизень", "Slime", "#B6F58A", "#3FAF63",
            ".........", "XXXXXXXXX", "XXXXXXXXX", "XeeXXXeeX", "XeeXXXeeX",
            "XXXXXXXXX", "XXXXXeXXX", "XXXXXXXXX", "XXXXXXXXX", ".........");
        add(all, "skeleton", "Череп", "Skull", "#FFFFFF", "#A9B4D6",
            "..XXXXX..", ".XXXXXXX.", "XXXXXXXXX", "XeeXXXeeX", "XeeXXXeeX",
            "XXXXeXXXX", ".XXXXXXX.", "..XXXXX..", "..X.X.X..", "..X.X.X..");
        add(all, "wolf", "Волк", "Wolf", "#F1F3F7", "#8D97AD",
            "XX.....XX", "XXX...XXX", "XXXXXXXXX", "XXXXXXXXX", "XeXXXXXeX",
            "XXXXXXXXX", ".XX...XX.", "..X.e.X..", "..XXXXX..", "...XXX...");
        add(all, "pumpkin", "Тыква", "Pumpkin", "#FFC15A", "#E8661B",
            "....X....", "...XX....", ".XXXXXXX.", "XXXXXXXXX", "XeeXXXeeX",
            "XXeXXXeXX", "XXXXXXXXX", "XeXeXeXeX", "XXeXeXeXX", ".XXXXXXX.");
        // Звери
        add(all, "cat", "Кот", "Cat", "#FFD08A", "#F0743A",
            "X.......X", "XX.....XX", "XXXXXXXXX", "XXXXXXXXX", "XeeXXXeeX",
            "XXXXXXXXX", "XXXXeXXXX", "XXXeXeXXX", ".XXXXXXX.", "..XXXXX..");
        add(all, "fox", "Лиса", "Fox", "#FFB066", "#E5502B",
            "X.......X", "XX.....XX", "XXX...XXX", "XXXXXXXXX", "XXXXXXXXX",
            "XeXXXXXeX", "XXXXXXXXX", ".XXXXXXX.", "..XXeXX..", "...XXX...");
        add(all, "owl", "Сова", "Owl", "#FFE7A8", "#C98A3C",
            "X.......X", "XXXXXXXXX", "X...X...X", "X.e.X.e.X", "X...X...X",
            "XXXXeXXXX", "XXXXXXXXX", "X.X.X.X.X", ".XXXXXXX.", "..X...X..");
        add(all, "panda", "Панда", "Panda", "#FFFFFF", "#C9D0DE",
            "ee.....ee", "eeXXXXXee", ".XXXXXXX.", "XXXXXXXXX", "XeeXXXeeX",
            "XeeXXXeeX", "XXXXeXXXX", "XXXeXeXXX", ".XXXXXXX.", "..XXXXX..");
        add(all, "penguin", "Пингвин", "Penguin", "#8FB7FF", "#3C5CB8",
            "...XXX...", "..XXXXX..", ".XeXXXeX.", ".XXXeXXX.", "XX.....XX",
            "XX.....XX", "XX.....XX", ".X.....X.", "..XXXXX..", "..ee.ee..");
        add(all, "fish", "Рыбка", "Fish", "#9BE7FF", "#3C7CF0",
            ".........", "...XXX...", "..XXXXX.X", ".XeXXXXXX", "XXXXXXXX.",
            "XXXXXXXX.", ".XXXXXXXX", "..XXXXX.X", "...XXX...", ".........");
        add(all, "butterfly", "Бабочка", "Butterfly", "#7CF2D4", "#C48BFF",
            "..X...X..", "...X.X...", "XXX.e.XXX", "XXXXeXXXX", "XXXXeXXXX",
            ".XXXeXXX.", ".XXXeXXX.", "XXXXeXXXX", "XXX.e.XXX", "XX.....XX");
        // Защита
        add(all, "lock", "Замок", "Lock", "#FFE89A", "#F59A23",
            "...XXX...", "..X...X..", "..X...X..", "..X...X..", "XXXXXXXXX",
            "XXXXXXXXX", "XXXeeeXXX", "XXXXeXXXX", "XXXXeXXXX", "XXXXXXXXX");
        add(all, "key", "Ключ", "Key", "#FFF0A8", "#E8A422",
            "..XXXXX..", ".XX...XX.", ".X..e..X.", ".XX...XX.", "..XXXXX..",
            "....X....", "....X....", "....XXX..", "....X....", "....XX...");
        add(all, "shield", "Щит", "Shield", "#A8D8FF", "#3F6FE0",
            "XXXXXXXXX", "XXXXXXXXX", "XXXXXXXeX", "XXXXXXeeX", "XeXXXeeXX",
            "XeeXeeXXX", ".XeeeXXX.", ".XXeXXXX.", "..XXXXX..", "....X....");
        add(all, "sword", "Меч", "Sword", "#C9F4FF", "#3E8BF2",
            "......XXX", ".....XXXX", "....XXXX.", "...XXXX..", "e.XXXX...",
            ".eXXX....", "..eX.....", ".XXee....", "XX..e....", "X........");
        add(all, "chest", "Сундук", "Chest", "#FFC980", "#B4642A",
            ".........", ".XXXXXXX.", "XXXXXXXXX", "XXXXXXXXX", ".........",
            "XXXeeeXXX", "XXXeXeXXX", "XXXXXXXXX", "XXXXXXXXX", ".........");
        add(all, "potion", "Зелье", "Potion", "#E7B8FF", "#8E3FE8",
            "...XXX...", "....X....", "...X.X...", "...X.X...", "..X...X..",
            ".X.....X.", "XeeeeeeeX", "XeeXeeeeX", "XeeeeeXeX", ".XXXXXXX.");
        // Награды
        add(all, "heart", "Сердце", "Heart", "#FF9DB0", "#E0245E",
            ".........", ".XX...XX.", "XeXX.XXXX", "XeXXXXXXX", "XXXXXXXXX",
            "XXXXXXXXX", ".XXXXXXX.", "..XXXXX..", "...XXX...", "....X....");
        add(all, "star", "Звезда", "Star", "#FFF3A6", "#FFA51F",
            "....X....", "...XXX...", "...XXX...", "XXXXXXXXX", ".XXeXeXX.",
            "..XXXXX..", "..XXXXX..", ".XXXXXXX.", ".XXX.XXX.", "XX.....XX");
        add(all, "crown", "Корона", "Crown", "#FFF1A0", "#EFA318",
            ".........", "....e....", "X...X...X", "XX.XXX.XX", "XXXXXXXXX",
            "XXXXXXXXX", "XeXXeXXeX", "XXXXXXXXX", ".........", "XXXXXXXXX");
        add(all, "gem", "Алмаз", "Diamond", "#C8FBFF", "#1FB5D6",
            ".........", "..XXXXX..", ".XeXXXXX.", "XeXXXXXXX", "XXXXXXXXX",
            ".XXXXXXX.", "..XXXXX..", "...XXX...", "....X....", ".........");
        add(all, "gift", "Подарок", "Gift", "#FF9AA8", "#D93A63",
            "..ee.ee..", ".e..e..e.", "..eeeee..", "XXXXeXXXX", "XXXXeXXXX",
            "eeeeeeeee", "XXXXeXXXX", "XXXXeXXXX", "XXXXeXXXX", "XXXXeXXXX");
        // Небо и природа
        add(all, "sun", "Солнце", "Sun", "#FFF6A8", "#FF9A1F",
            "....X....", ".X..X..X.", "..XXXXX..", "..XeXeX..", "XXXXXXXXX",
            "..XXXXX..", "..XeeeX..", "..XXXXX..", ".X..X..X.", "....X....");
        add(all, "moon", "Луна", "Moon", "#FFF8D6", "#9AA6E8",
            "...XXXX..", ".XXXX....", ".XXX...e.", "XXX......", "XeX......",
            "XXX......", "XXXX.....", ".XXXX...X", ".XXXXXXX.", "...XXXX..");
        add(all, "snowflake", "Снежинка", "Snowflake", "#EAFBFF", "#6FB4FF",
            "....X....", "..X.X.X..", ".X.XXX.X.", "..X.X.X..", "XXXXeXXXX",
            "XXXXeXXXX", "..X.X.X..", ".X.XXX.X.", "..X.X.X..", "....X....");
        add(all, "flame", "Огонь", "Flame", "#FFE15A", "#F0401F",
            "....X....", "...XX....", "...XXX.X.", ".X.XXXXX.", ".XXXXXXXX",
            "XXXXeXXXX", "XXXeeeXXX", "XXeeeeeXX", ".XeeeeeX.", "..XXXXX..");
        add(all, "lightning", "Молния", "Lightning", "#FFF89C", "#FFB300",
            ".....XXX.", "....XXX..", "...XXX...", "..XXX....", ".XXXXXXX.",
            "....XXX..", "...XXX...", "..XX.....", ".XX......", ".e.......");
        add(all, "flower", "Цветок", "Flower", "#FFB1D0", "#D946A0",
            "...XXX...", ".XXXXXXX.", "XXXeeeXXX", "XXXeeeXXX", ".XXXXXXX.",
            "...XXX...", "....X....", ".XX.X.XX.", "..XXXXX..", "....X....");
        add(all, "mushroom", "Гриб", "Mushroom", "#FF8A80", "#C62F45",
            "...XXX...", ".XXeXXXX.", "XXXXXXeXX", "XeXXXXXXX", "XXXXeXXXX",
            "XXXXXXXXX", "...eee...", "...eee...", "..eeeee..", ".........");
        add(all, "tree", "Ёлка", "Pine", "#9DF58F", "#1F8F55",
            "....e....", "...XXX...", "..XXeXX..", "...XXX...", "..XXXXX..",
            ".XeXXXXX.", "..XXXXX..", ".XXXXXeX.", "XXXXXXXXX", "....X....");
        // Техника
        add(all, "rocket", "Ракета", "Rocket", "#FFD3A0", "#EE5A3C",
            "....X....", "...XXX...", "..XXXXX..", "..XeeeX..", "..XeeeX..",
            "..XXXXX..", ".XXXXXXX.", "XXXXXXXXX", "XX.eee.XX", "....e....");
        add(all, "robot", "Робот", "Robot", "#D4E4F7", "#6C84AE",
            "....e....", "....X....", ".XXXXXXX.", "XX.....XX", "XX.e.e.XX",
            "XX.....XX", ".XXXXXXX.", "..XeeeX..", ".XXXXXXX.", ".XX...XX.");
        add(all, "invader", "Пришелец", "Invader", "#8CFFC8", "#2BB58A",
            ".........", "..X...X..", "...X.X...", "..XXXXX..", ".XXeXeXX.",
            "XXXXXXXXX", "X.XXXXX.X", "X.X...X.X", "...X.X...", ".........");
        return all;
    }

    private static void add(Map<String, Figure> all, String id, String name, String nameEn, String top, String bottom,
                            String... shape) {
        Figure figure = new Figure();
        figure.NAME = name;
        figure.NAME_EN = nameEn;
        figure.TOP_COLOR = top;
        figure.BOTTOM_COLOR = bottom;
        figure.SHAPE = new ArrayList<>(List.of(shape));
        all.put(id, figure);
    }
}
