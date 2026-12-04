package ru.privatenull.pnauth.message.render;

import ru.privatenull.pnauth.message.MessageFormat;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Converts the built-in legacy templates to the configured wire format. */
public final class MessageRenderers {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([^{}]+)}");
    private static final char MINI_OPEN_MARKER = '\u0000';
    private static final char MINI_CLOSE_MARKER = '\u0001';

    private static final Pattern MINI_GRADIENT_OPEN = Pattern.compile("(?i)<gradient:[^>]+>");
    private static final Pattern MINI_GRADIENT_CLOSE = Pattern.compile("(?i)</gradient>");
    private static final Pattern MINI_HEX_CLOSE = Pattern.compile("(?i)</(?:#[0-9a-f]{6}|color|colour|c)>");
    private static final Pattern MINI_BOLD_OPEN = Pattern.compile("(?i)<(?:bold|b)>");
    private static final Pattern MINI_ITALIC_OPEN = Pattern.compile("(?i)<(?:italic|i)>");
    private static final Pattern MINI_UNDERLINED_OPEN = Pattern.compile("(?i)<(?:underlined|u)>");
    private static final Pattern MINI_STRIKETHROUGH_OPEN = Pattern.compile("(?i)<(?:strikethrough|st)>");
    private static final Pattern MINI_OBFUSCATED_OPEN = Pattern.compile("(?i)<(?:obfuscated|obf)>");
    private static final Pattern MINI_DECORATION_CLOSE = Pattern.compile("(?i)</(?:bold|b|italic|i|underlined|u|strikethrough|st|obfuscated|obf)>");
    private static final Pattern MINI_RESET = Pattern.compile("(?i)<reset>");
    private static final Pattern MINI_HEX_OPEN = Pattern.compile("(?i)<(?:(?:color|colour|c):)?#([0-9a-f]{6})>");
    private static final Pattern HEX_TAG_NAME = Pattern.compile("#[0-9a-f]{6}");

    /** A MiniMessage tag; quoted arguments may hold nested tags, as hover cards do. */
    private static final Pattern MINI_TAG = Pattern.compile(
        "<(/?[a-z][a-z0-9_-]*(?::(?:'[^']*'|\"[^\"]*\"|[^<>'\"])*)?|/?#[0-9a-f]{6})>",
        Pattern.CASE_INSENSITIVE);
    private static final Set<String> MINI_TAGS = Set.of(
        "reset", "bold", "b", "italic", "i", "underlined", "u", "strikethrough", "st",
        "obfuscated", "obf", "color", "colour", "c", "click", "hover", "insertion", "font",
        "gradient", "rainbow", "transition", "newline", "br", "keybind", "selector", "score",
        "nbt", "translatable", "lang", "fallback", "auth"
    );

    private static final Map<String, String> COLORS = Map.ofEntries(
        Map.entry("0", "black"), Map.entry("1", "dark_blue"), Map.entry("2", "dark_green"),
        Map.entry("3", "dark_aqua"), Map.entry("4", "dark_red"), Map.entry("5", "dark_purple"),
        Map.entry("6", "gold"), Map.entry("7", "gray"), Map.entry("8", "dark_gray"),
        Map.entry("9", "blue"), Map.entry("a", "green"), Map.entry("b", "aqua"),
        Map.entry("c", "red"), Map.entry("d", "light_purple"), Map.entry("e", "yellow"),
        Map.entry("f", "white")
    );

    private static final Map<String, String> COLOR_CODES = Map.ofEntries(
        Map.entry("black", "&0"), Map.entry("dark_blue", "&1"), Map.entry("dark_green", "&2"),
        Map.entry("dark_aqua", "&3"), Map.entry("dark_red", "&4"), Map.entry("dark_purple", "&5"),
        Map.entry("gold", "&6"), Map.entry("gray", "&7"), Map.entry("dark_gray", "&8"),
        Map.entry("blue", "&9"), Map.entry("green", "&a"), Map.entry("aqua", "&b"),
        Map.entry("red", "&c"), Map.entry("light_purple", "&d"), Map.entry("yellow", "&e"),
        Map.entry("white", "&f")
    );

    private MessageRenderers() {
    }

    public static MessageRenderer forFormat(MessageFormat format) {
        MessageFormat selected = format != null ? format : MessageFormat.LEGACY;
        return new Renderer(selected);
    }

    public static String toLegacy(String value, MessageFormat format) {
        if (value == null) {
            return "";
        }
        MessageFormat selected = format != null ? format : MessageFormat.LEGACY;
        return switch (selected) {
            case LEGACY -> value;
            case MINI_MESSAGE -> miniToLegacy(value);
            case JSON -> jsonToLegacy(value);
            case PLAIN -> value;
        };
    }

    private static final class Renderer implements MessageRenderer {
        private final MessageFormat format;

        private Renderer(MessageFormat format) {
            this.format = format;
        }

        @Override
        public MessageFormat format() {
            return format;
        }

        @Override
        public String render(String template) {
            return render(template, Map.of());
        }

        @Override
        public String render(String template, Map<String, String> replacements) {
            String source = template != null ? template : "";
            if (format == MessageFormat.JSON) {
                String jsonTemplate = renderJsonTemplate(source, replacements != null ? replacements : Map.of());
                if (jsonTemplate != null) {
                    return jsonTemplate;
                }
            }

            boolean interactive = source.toLowerCase(Locale.ROOT).contains("<auth:");
            String value = replacePlaceholders(source, replacements, format == MessageFormat.MINI_MESSAGE || interactive);
            // An auth action marks a complete MiniMessage document. Re-converting it as
            // legacy would escape nested hover tags and expose their markup to the player.
            if (interactive) {
                return restoreMiniMarkers(value);
            }
            return switch (format) {
                case LEGACY -> value;
                case MINI_MESSAGE -> restoreMiniMarkers(toMiniMessage(value));
                case JSON -> toJson(value);
                case PLAIN -> stripFormatting(value);
            };
        }

        private String renderJsonTemplate(String source, Map<String, String> replacements) {
            try {
                JsonNode root = JSON.readTree(source);
                if (root == null) {
                    return null;
                }
                return JSON.writeValueAsString(replaceJsonText(root, replacements));
            } catch (JsonProcessingException ignored) {
                return null;
            }
        }
    }

    private static JsonNode replaceJsonText(JsonNode value, Map<String, String> replacements) {
        if (value.isTextual()) {
            return JSON.getNodeFactory().textNode(replacePlaceholders(value.textValue(), replacements, false));
        }
        if (value.isArray()) {
            ArrayNode result = JSON.createArrayNode();
            for (JsonNode item : value) {
                result.add(replaceJsonText(item, replacements));
            }
            return result;
        }
        if (value.isObject()) {
            ObjectNode result = JSON.createObjectNode();
            value.fields().forEachRemaining(entry -> result.set(entry.getKey(), replaceJsonText(entry.getValue(), replacements)));
            return result;
        }
        return value.deepCopy();
    }

    private static String replacePlaceholders(String template, Map<String, String> replacements, boolean protectMiniTags) {
        if (replacements == null || replacements.isEmpty()) {
            return template;
        }
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder result = new StringBuilder(template.length());
        int cursor = 0;
        while (matcher.find()) {
            String key = matcher.group(1);
            if (!replacements.containsKey(key)) {
                continue;
            }
            result.append(template, cursor, matcher.start());
            String replacement = sanitizeReplacement(replacements.get(key));
            if (protectMiniTags) {
                replacement = replacement.replace('<', MINI_OPEN_MARKER).replace('>', MINI_CLOSE_MARKER);
            }
            result.append(replacement);
            cursor = matcher.end();
        }
        return cursor == 0 ? template : result.append(template, cursor, template.length()).toString();
    }

    private static String sanitizeReplacement(String value) {
        return stripFormatting(value != null ? value : "");
    }

    private static String restoreMiniMarkers(String value) {
        return value.replace(String.valueOf(MINI_OPEN_MARKER), "\\<")
            .replace(String.valueOf(MINI_CLOSE_MARKER), "\\>");
    }

    private static String toMiniMessage(String value) {
        StringBuilder result = new StringBuilder();
        for (Segment segment : segments(value)) {
            appendMiniOpen(result, segment.style());
            result.append(escapeMiniText(segment.text()));
            appendMiniClose(result, segment.style());
        }
        return result.toString();
    }

    private static String toJson(String value) {
        ArrayNode result = JSON.createArrayNode();
        for (Segment segment : segments(value)) {
            ObjectNode part = result.addObject();
            part.put("text", segment.text());
            appendJsonStyle(part, segment.style());
        }
        try {
            return JSON.writeValueAsString(result);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not render message JSON", exception);
        }
    }

    private static void appendJsonStyle(ObjectNode node, Style style) {
        if (style.color() != null) {
            node.put("color", style.color());
        }
        if (style.bold()) {
            node.put("bold", true);
        }
        if (style.italic()) {
            node.put("italic", true);
        }
        if (style.underlined()) {
            node.put("underlined", true);
        }
        if (style.strikethrough()) {
            node.put("strikethrough", true);
        }
        if (style.obfuscated()) {
            node.put("obfuscated", true);
        }
    }

    private static void appendMiniOpen(StringBuilder result, Style style) {
        if (style.color() != null) {
            result.append('<').append(style.color()).append('>');
        }
        if (style.bold()) {
            result.append("<bold>");
        }
        if (style.italic()) {
            result.append("<italic>");
        }
        if (style.underlined()) {
            result.append("<underlined>");
        }
        if (style.strikethrough()) {
            result.append("<strikethrough>");
        }
        if (style.obfuscated()) {
            result.append("<obfuscated>");
        }
    }

    private static void appendMiniClose(StringBuilder result, Style style) {
        if (style.obfuscated()) {
            result.append("</obfuscated>");
        }
        if (style.strikethrough()) {
            result.append("</strikethrough>");
        }
        if (style.underlined()) {
            result.append("</underlined>");
        }
        if (style.italic()) {
            result.append("</italic>");
        }
        if (style.bold()) {
            result.append("</bold>");
        }
        if (style.color() != null) {
            result.append("</").append(style.color()).append('>');
        }
    }

    private static String stripFormatting(String value) {
        StringBuilder result = new StringBuilder(value.length());
        int index = 0;
        while (index < value.length()) {
            LegacyCode code = legacyCodeAt(value, index);
            if (code != null) {
                index = code.lastIndex();
            } else {
                result.append(value.charAt(index));
            }
            index++;
        }
        return result.toString();
    }

    private static String miniToLegacy(String value) {
        String result = value;
        for (Map.Entry<String, String> entry : COLOR_CODES.entrySet()) {
            String name = entry.getKey();
            String code = entry.getValue();
            result = result.replace("<" + name + ">", code)
                .replace("<color:" + name + ">", code)
                .replace("<colour:" + name + ">", code)
                .replace("<c:" + name + ">", code)
                .replace("</" + name + ">", "&r");
        }
        result = replaceMiniHexColors(result);
        result = MINI_GRADIENT_OPEN.matcher(result).replaceAll("&a&l");
        result = MINI_GRADIENT_CLOSE.matcher(result).replaceAll("&r");
        result = MINI_HEX_CLOSE.matcher(result).replaceAll("&r");
        result = MINI_BOLD_OPEN.matcher(result).replaceAll("&l");
        result = MINI_ITALIC_OPEN.matcher(result).replaceAll("&o");
        result = MINI_UNDERLINED_OPEN.matcher(result).replaceAll("&n");
        result = MINI_STRIKETHROUGH_OPEN.matcher(result).replaceAll("&m");
        result = MINI_OBFUSCATED_OPEN.matcher(result).replaceAll("&k");
        result = MINI_DECORATION_CLOSE.matcher(result).replaceAll("&r");
        result = MINI_RESET.matcher(result).replaceAll("&r");
        return result;
    }

    private static String replaceMiniHexColors(String value) {
        Matcher matcher = MINI_HEX_OPEN.matcher(value);
        StringBuilder result = new StringBuilder();
        int cursor = 0;
        while (matcher.find()) {
            result.append(value, cursor, matcher.start());
            result.append(hexLegacy(matcher.group(1)));
            cursor = matcher.end();
        }
        return cursor == 0 ? value : result.append(value, cursor, value.length()).toString();
    }

    private static String jsonToLegacy(String value) {
        try {
            JsonNode root = JSON.readTree(value);
            if (root == null) {
                return "";
            }
            StringBuilder result = new StringBuilder();
            appendJsonLegacy(root, result, Style.EMPTY);
            return result.toString();
        } catch (JsonProcessingException ignored) {
            return stripFormatting(value);
        }
    }

    private static void appendJsonLegacy(JsonNode node, StringBuilder result, Style inherited) {
        if (node.isTextual()) {
            appendLegacySegment(result, new Segment(node.textValue(), inherited));
            return;
        }
        if (node.isArray()) {
            for (JsonNode child : node) {
                appendJsonLegacy(child, result, inherited);
            }
            return;
        }
        if (!node.isObject()) {
            return;
        }

        Style style = jsonStyle(node, inherited);
        JsonNode text = node.get("text");
        if (text != null && text.isTextual()) {
            appendLegacySegment(result, new Segment(text.textValue(), style));
        }
        JsonNode extra = node.get("extra");
        if (extra != null) {
            appendJsonLegacy(extra, result, style);
        }
    }

    private static Style jsonStyle(JsonNode node, Style inherited) {
        String color = node.hasNonNull("color") ? node.get("color").asText() : inherited.color();
        return new Style(
            color,
            node.has("bold") ? node.get("bold").asBoolean() : inherited.bold(),
            node.has("italic") ? node.get("italic").asBoolean() : inherited.italic(),
            node.has("underlined") ? node.get("underlined").asBoolean() : inherited.underlined(),
            node.has("strikethrough") ? node.get("strikethrough").asBoolean() : inherited.strikethrough(),
            node.has("obfuscated") ? node.get("obfuscated").asBoolean() : inherited.obfuscated()
        );
    }

    private static void appendLegacySegment(StringBuilder result, Segment segment) {
        Style style = segment.style();
        if (style.color() != null) {
            result.append(legacyColor(style.color()));
        }
        if (style.bold()) {
            result.append("&l");
        }
        if (style.italic()) {
            result.append("&o");
        }
        if (style.underlined()) {
            result.append("&n");
        }
        if (style.strikethrough()) {
            result.append("&m");
        }
        if (style.obfuscated()) {
            result.append("&k");
        }
        result.append(segment.text());
    }

    private static String legacyColor(String color) {
        if (color.startsWith("#") && color.length() == 7) {
            return hexLegacy(color.substring(1));
        }
        String mapped = COLOR_CODES.get(color.toLowerCase(Locale.ROOT));
        return mapped != null ? mapped : "";
    }

    private static String hexLegacy(String hex) {
        StringBuilder result = new StringBuilder("&x");
        for (int i = 0; i < hex.length(); i++) {
            result.append('&').append(hex.charAt(i));
        }
        return result.toString();
    }

    private static String escapeMiniText(String value) {
        StringBuilder result = new StringBuilder();
        int start = 0;
        Matcher matcher = MINI_TAG.matcher(value);
        while (matcher.find()) {
            result.append(escapeMiniLiteral(value.substring(start, matcher.start())));
            String tag = matcher.group(1).toLowerCase(Locale.ROOT);
            result.append(isMiniTag(tag) ? matcher.group() : escapeMiniLiteral(matcher.group()));
            start = matcher.end();
        }
        return result.append(escapeMiniLiteral(value.substring(start))).toString();
    }

    private static String escapeMiniLiteral(String value) {
        return value.replace("\\", "\\\\").replace("<", "\\<");
    }

    private static boolean isMiniTag(String tag) {
        String name = tag.startsWith("/") ? tag.substring(1) : tag;
        int separator = name.indexOf(':');
        String base = separator < 0 ? name : name.substring(0, separator);
        return COLOR_CODES.containsKey(base) || HEX_TAG_NAME.matcher(base).matches() || MINI_TAGS.contains(base);
    }

    private static List<Segment> segments(String value) {
        List<Segment> result = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        Style style = Style.EMPTY;
        int index = 0;
        while (index < value.length()) {
            LegacyCode code = legacyCodeAt(value, index);
            if (code != null) {
                if (text.length() > 0) {
                    result.add(new Segment(text.toString(), style));
                    text.setLength(0);
                }
                style = code.apply(style);
                index = code.lastIndex();
            } else {
                text.append(value.charAt(index));
            }
            index++;
        }
        if (text.length() > 0 || result.isEmpty()) {
            result.add(new Segment(text.toString(), style));
        }
        return result;
    }

    private static LegacyCode legacyCodeAt(String value, int index) {
        if (index + 1 >= value.length()) {
            return null;
        }
        char prefix = value.charAt(index);
        if (prefix != '&' && prefix != '§') {
            return null;
        }
        char code = Character.toLowerCase(value.charAt(index + 1));
        String color = COLORS.get(String.valueOf(code));
        if (color != null) {
            return new LegacyCode(index + 1, new Style(color, false, false, false, false, false));
        }
        if (code == 'r') {
            return new LegacyCode(index + 1, Style.EMPTY);
        }
        if (code == 'k') {
            return new LegacyCode(index + 1, null, Decoration.OBFUSCATED);
        }
        if (code == 'l') {
            return new LegacyCode(index + 1, null, Decoration.BOLD);
        }
        if (code == 'm') {
            return new LegacyCode(index + 1, null, Decoration.STRIKETHROUGH);
        }
        if (code == 'n') {
            return new LegacyCode(index + 1, null, Decoration.UNDERLINED);
        }
        if (code == 'o') {
            return new LegacyCode(index + 1, null, Decoration.ITALIC);
        }
        if (code == '#' && index + 7 < value.length() && isHex(value, index + 2, 6)) {
            return new LegacyCode(
                index + 7,
                new Style("#" + value.substring(index + 2, index + 8).toLowerCase(Locale.ROOT), false, false, false, false, false)
            );
        }
        if (code == 'x') {
            StringBuilder hex = new StringBuilder(6);
            int cursor = index + 2;
            while (hex.length() < 6 && cursor + 1 < value.length()
                && (value.charAt(cursor) == '&' || value.charAt(cursor) == '§')
                && Character.digit(value.charAt(cursor + 1), 16) >= 0) {
                hex.append(value.charAt(cursor + 1));
                cursor += 2;
            }
            if (hex.length() == 6) {
                return new LegacyCode(
                    cursor - 1,
                    new Style("#" + hex.toString().toLowerCase(Locale.ROOT), false, false, false, false, false)
                );
            }
        }
        return null;
    }

    private static boolean isHex(String value, int start, int length) {
        for (int i = start; i < start + length; i++) {
            if (Character.digit(value.charAt(i), 16) < 0) {
                return false;
            }
        }
        return true;
    }

    private record Segment(String text, Style style) {
    }

    private record Style(
        String color,
        boolean bold,
        boolean italic,
        boolean underlined,
        boolean strikethrough,
        boolean obfuscated
    ) {
        private static final Style EMPTY = new Style(null, false, false, false, false, false);

        private Style with(Decoration decoration) {
            return switch (decoration) {
                case BOLD -> new Style(color, true, italic, underlined, strikethrough, obfuscated);
                case ITALIC -> new Style(color, bold, true, underlined, strikethrough, obfuscated);
                case UNDERLINED -> new Style(color, bold, italic, true, strikethrough, obfuscated);
                case STRIKETHROUGH -> new Style(color, bold, italic, underlined, true, obfuscated);
                case OBFUSCATED -> new Style(color, bold, italic, underlined, strikethrough, true);
            };
        }
    }

    private record LegacyCode(int lastIndex, Style replacement, Decoration decoration) {
        private LegacyCode(int lastIndex, Style replacement) {
            this(lastIndex, replacement, null);
        }

        private Style apply(Style previous) {
            if (replacement != null) {
                return replacement;
            }
            return decoration != null ? previous.with(decoration) : previous;
        }
    }

    private enum Decoration {
        BOLD,
        ITALIC,
        UNDERLINED,
        STRIKETHROUGH,
        OBFUSCATED
    }
}
