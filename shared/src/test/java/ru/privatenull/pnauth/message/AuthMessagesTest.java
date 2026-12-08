package ru.privatenull.pnauth.message;

import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.config.texts.AuthMessagesYamlConfig;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.message.render.MessageRenderers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.UUID;
import ru.privatenull.pnauth.verification.bot.Markup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthMessagesTest {
    @Test
    void loadsRussianAndEnglishBundles() {
        assertTrue(AuthMessages.load("ru").text("prompt.unregistered").contains("Аккаунт"));
        assertTrue(AuthMessages.load("en").text("access.blocked").contains("Authenticate first."));
    }

    @Test
    void defaultCommandUsageIsAStyledComponentInsteadOfEscapedMarkup() throws IOException {
        AuthMessages messages = AuthMessages.load("ru", MessageFormat.MINI_MESSAGE);
        String rendered = messages.text("usage.register");
        Component component = MessageComponents.deserialize(rendered, MessageFormat.MINI_MESSAGE);
        String plain = MessageComponents.serializePlain(component);
        String json = MessageComponents.serializeJson(component);

        assertTrue(plain.startsWith("  ✦"), plain);
        assertTrue(plain.contains("Использование: /register"));
        assertFalse(plain.contains("<dark_gray>"));
        assertTrue(json.contains("gradient") || json.contains("color"));
    }

    @Test
    void welcomeCardShowsPlayerNameAndFallsBackToPrompt() throws IOException {
        for (String locale : List.of("ru", "en")) {
            AuthMessages messages = AuthMessages.load(locale, MessageFormat.MINI_MESSAGE);
            for (AuthStatus status : List.of(AuthStatus.UNREGISTERED, AuthStatus.UNAUTHENTICATED)) {
                String plain = MessageComponents.serializePlain(MessageComponents.deserialize(
                    messages.welcome(status, "Steve_1", null), MessageFormat.MINI_MESSAGE));
                assertTrue(plain.contains("Steve_1"), plain);
                assertTrue(plain.contains("████████"), plain);
                assertFalse(plain.contains("<click"), plain);
                assertFalse(plain.contains("{player}"), plain);
            }
            assertEquals(messages.prompt(AuthStatus.AUTHENTICATED), messages.welcome(AuthStatus.AUTHENTICATED, "Steve", null));
        }
    }

    @Test
    void registrationCardKeepsAnyPasswordInsideHoverOnly() throws IOException {
        List<String> passwords = List.of(
            "simple123", "it's", "a<b>c", "<red>x", "back\\slash", "tail\\", "q\"uote", "&aGreen", "{player}", "'>x");
        for (String locale : List.of("ru", "en")) {
            AuthMessages messages = AuthMessages.load(locale, MessageFormat.MINI_MESSAGE);
            for (String password : passwords) {
                Component component = MessageComponents.deserialize(
                    messages.registered("Steve", password, null), MessageFormat.MINI_MESSAGE);
                String plain = MessageComponents.serializePlain(component);
                assertTrue(plain.contains("Steve"), plain);
                assertFalse(plain.contains(password), password + " is visible: " + plain);
                assertFalse(plain.contains("<hover"), plain);

                List<String> hovered = new ArrayList<>();
                collectHoverText(component, hovered);
                assertTrue(hovered.stream().anyMatch(text -> text.contains(password)), password + " -> " + hovered);
            }
        }
    }

    private static void collectHoverText(Component component, List<String> result) {
        var hover = component.hoverEvent();
        if (hover != null && hover.value() instanceof Component value) {
            result.add(MessageComponents.serializePlain(value));
        }
        component.children().forEach(child -> collectHoverText(child, result));
    }

    @Test
    void ghastCardsFollowTheViewChosenByThePlayer() throws IOException {
        AuthMessages messages = AuthMessages.load("ru", MessageFormat.MINI_MESSAGE);
        UUID player = UUID.randomUUID();
        for (String key : List.of("welcome.unregistered", "auth.wrong_password", "auth.passwords_mismatch",
            "auth.password_format", "auth.locked", "reminder.urgent")) {
            String full = plainText(messages.card(key, player, GhastCard.Mood.ERROR, Map.of("player", "Steve")));
            assertTrue(full.contains("████████") && full.contains("Краткий вид"), full);
            assertFalse(full.contains("<"), full);

            messages.views().toggle(player);
            String compact = plainText(messages.views().redraw(player));
            assertFalse(compact.contains("█"), compact);
            assertTrue(compact.contains("Полный вид"), compact);
            messages.views().toggle(player);
        }
        messages.registered("Steve", "secret", player);
        assertEquals(null, messages.views().redraw(player));
    }

    private static String plainText(String rendered) throws IOException {
        return MessageComponents.serializePlain(MessageComponents.deserialize(rendered, MessageFormat.MINI_MESSAGE));
    }

    @Test
    void passwordLengthCardNamesTheLimits() throws IOException {
        AuthMessages messages = AuthMessages.load("ru", MessageFormat.MINI_MESSAGE);
        String plain = plainText(messages.card("auth.password_format", null, GhastCard.Mood.URGENT,
            Map.of("min", "6", "max", "64")));
        assertTrue(plain.contains("от 6 до 64") && plain.contains("████████"), plain);
    }

    @Test
    void linkCardNamesTheMessengerAndOpensItsChat() throws IOException {
        for (String locale : List.of("ru", "en")) {
            AuthMessages messages = AuthMessages.load(locale, MessageFormat.MINI_MESSAGE);
            String raw = messages.card("link.code", null, GhastCard.Mood.IDLE, Map.of(
                "code", "AB12CD", "service", "VK", "id", "vk", "url", "https://vk.me/pnserver",
                "hint", "hint", "minutes", "5"));
            assertTrue(raw.contains("https://vk.me/pnserver") && raw.contains("AB12CD"), raw);
            assertTrue(plainText(raw).contains("VK"), raw);
            assertFalse(raw.contains("Telegram") || raw.contains("{service}"), raw);
            String status = messages.text("link.status_free", Map.of("service", "Discord", "id", "discord"));
            assertTrue(status.contains("/link discord"), status);
        }
    }

    @Test
    void botTextsFollowEachMessengerMarkup() {
        String html = "<b>{player}</b> <code>x</code> <tg-spoiler>p</tg-spoiler>";
        assertEquals("**{player}** `x` ||p||", Markup.MARKDOWN.convert(html));
        assertEquals("{player} x p", Markup.PLAIN.convert(html));
        assertEquals("a\\*b\\_c", Markup.MARKDOWN.escape("a*b_c"));
        assertEquals("&lt;b&gt;", Markup.HTML.escape("<b>"));
    }

    @Test
    void ghastIsNeverStretchedByLongText() {
        String tall = "1\n2\n3\n4\n5\n6\n7\n8\n9";
        assertFalse(GhastCard.full(GhastStyle.DEFAULT, GhastCard.Mood.IDLE, tall, "view").contains("█"));
        assertEquals(8, GhastCard.full(GhastStyle.DEFAULT, GhastCard.Mood.IDLE, "title", "view").trim().split("\n").length);
    }

    @Test
    void rendersSupportedMessageFormats() {
        String legacy = "&cRed {name}&r";
        assertEquals(legacy, MessageRenderers.forFormat(MessageFormat.LEGACY).render(legacy));
        assertEquals(
            "<red>Red Alex</red>",
            MessageRenderers.forFormat(MessageFormat.MINI_MESSAGE)
                .render(legacy, Map.of("name", "Alex"))
        );
        assertEquals(
            "[{\"text\":\"Red Alex\",\"color\":\"red\"}]",
            MessageRenderers.forFormat(MessageFormat.JSON).render(legacy, Map.of("name", "Alex"))
        );
        assertEquals("Red Alex", MessageRenderers.forFormat(MessageFormat.PLAIN).render(legacy, Map.of("name", "Alex")));
    }

    @Test
    void convertsAllLegacyDecorationsForMiniMessageAndJson() {
        String legacy = "&cRed &lBold &oItalic &nUnderlined &mStruck &kMagic&r plain";

        String mini = MessageRenderers.forFormat(MessageFormat.MINI_MESSAGE).render(legacy);
        assertTrue(mini.contains("<red>Red </red>"));
        assertTrue(mini.contains("<bold>Bold "));
        assertTrue(mini.contains("<italic>Italic "));
        assertTrue(mini.contains("<underlined>Underlined "));
        assertTrue(mini.contains("<strikethrough>Struck "));
        assertTrue(mini.contains("<obfuscated>Magic</obfuscated>"));
        assertFalse(mini.contains("&l"));
        assertTrue(mini.endsWith(" plain"));

        String json = MessageRenderers.forFormat(MessageFormat.JSON).render(legacy);
        assertTrue(json.contains("\"color\":\"red\""));
        assertTrue(json.contains("\"bold\":true"));
        assertTrue(json.contains("\"italic\":true"));
        assertTrue(json.contains("\"underlined\":true"));
        assertTrue(json.contains("\"strikethrough\":true"));
        assertTrue(json.contains("\"obfuscated\":true"));
        assertFalse(json.contains("&l"));
    }

    @Test
    void preservesJsonComponentTemplatesAndEscapesReplacementValues() throws IOException {
        String template = "{\"text\":\"Open {name}\",\"clickEvent\":{\"action\":\"run_command\",\"value\":\"/msg {name}\"},\"hoverEvent\":{\"action\":\"show_text\",\"contents\":{\"text\":\"Details\"}}}";

        String rendered = MessageRenderers.forFormat(MessageFormat.JSON)
            .render(template, Map.of("name", "<red>&l\"Alex\""));
        JsonNode component = new ObjectMapper().readTree(rendered);

        assertEquals("Open <red>\"Alex\"", component.path("text").asText());
        assertEquals("/msg <red>\"Alex\"", component.path("clickEvent").path("value").asText());
        assertEquals("Details", component.path("hoverEvent").path("contents").path("text").asText());
        assertFalse(rendered.contains("&l"));
    }

    @Test
    void doesNotAllowPlaceholdersToInjectFormatting() {
        assertEquals(
            "Hello \\<red\\>Admin",
            MessageRenderers.forFormat(MessageFormat.MINI_MESSAGE)
                .render("Hello {name}", Map.of("name", "<red>&cAdmin"))
        );
    }

    @Test
    void preservesMiniMessageTagsInLocaleValues() {
        String value = "<hover:show_text:'Подробнее'><click:run_command:'/login'>Войти</click></hover>";
        assertEquals(value, MessageRenderers.forFormat(MessageFormat.MINI_MESSAGE).render(value));
    }

    @Test
    void parsesFormatAliases() {
        assertEquals(MessageFormat.MINI_MESSAGE, MessageFormat.parse("mini-message"));
        assertEquals(MessageFormat.JSON, MessageFormat.parse("component"));
        assertEquals(MessageFormat.PLAIN, MessageFormat.parse("plain_text"));
    }

    @Test
    void allLocalizedMessagesRenderCleanlyInMiniMessageWithoutLeakedMarkup() {
        Map<String, String> placeholders = Map.ofEntries(
            Map.entry("action", "Регистрация"),
            Map.entry("seconds", "45"),
            Map.entry("total", "60"),
            Map.entry("time", "00:45"),
            Map.entry("player", "Steve"),
            Map.entry("server", "auth"),
            Map.entry("count", "12"),
            Map.entry("provider", "Telegram"),
            Map.entry("reason", "cancelled"),
            Map.entry("error", "Invalid password"),
            Map.entry("secret", "JBSWY3DPEHPK3PXP"),
            Map.entry("uri", "otpauth://totp/pnAuth:Steve?secret=JBSWY3DPEHPK3PXP"),
            Map.entry("codes", "1111-2222"),
            Map.entry("answer", "7"),
            Map.entry("value", "7"),
            Map.entry("message", "Server restart soon"),
            Map.entry("section", "limbo")
        );

        for (String locale : List.of("ru", "en")) {
            AuthMessagesYamlConfig config = AuthMessagesYamlConfig.forLocale(locale);
            AuthMessages messages = config.toAuthMessages(MessageFormat.MINI_MESSAGE);
            for (String key : config.toDecoratedFlatMap().keySet()) {
                List<String> lines = "help".equals(key)
                    ? messages.lines(key)
                    : List.of(messages.text(key, placeholders));
                for (String rendered : lines) {
                    if ("help".equals(key) && rendered.isEmpty()) {
                        continue; // пустая строка-отступ перед заголовком
                    }
                    Component component = MessageComponents.deserialize(rendered, MessageFormat.MINI_MESSAGE);
                    String plain = MessageComponents.serializePlain(component);
                    assertFalse(plain.isBlank(), locale + ":" + key + " rendered blank");
                    assertFalse(plain.contains("<color"), locale + ":" + key + " leaked color tag: " + plain);
                    assertFalse(plain.contains("</color"), locale + ":" + key + " leaked closing color tag: " + plain);
                    assertFalse(plain.contains("<gradient"), locale + ":" + key + " leaked gradient tag: " + plain);
                    assertFalse(plain.contains("<click"), locale + ":" + key + " leaked click tag: " + plain);
                    assertFalse(plain.contains("<hover"), locale + ":" + key + " leaked hover tag: " + plain);
                    assertFalse(plain.contains("\\"), locale + ":" + key + " leaked backslash: " + plain);
                }
            }
        }
    }
}
