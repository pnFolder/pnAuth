package ru.privatenull.pnauth.message.render;

import ru.privatenull.pnauth.message.MessageFormat;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.nbt.api.BinaryTagHolder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Единая точка преобразования пользовательских строк в Adventure-компоненты.
 * Платформенные модули получают уже готовый компонент и только переводят его
 * в собственный тип API. Формат никогда не определяется по содержимому строки.
 */
public final class MessageComponents {
    private static volatile PnLogger logger;

    private static final String AVAILABLE_AUTH_ACTIONS = "open_dialog";
    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private static final GsonComponentSerializer GSON = GsonComponentSerializer.gson();
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
        .character('&')
        .hexColors()
        .useUnusualXRepeatedCharacterHexFormat()
        .build();
    private static final LegacyComponentSerializer LEGACY_SECTION = LegacyComponentSerializer.builder()
        .character('§')
        .hexColors()
        .useUnusualXRepeatedCharacterHexFormat()
        .build();
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private MessageComponents() {
    }

    /** Binds parsing errors to the active pnAuth module; null releases it on shutdown. */
    public static void logging(PnLogger logger) {
        MessageComponents.logger = logger;
    }

    private static TagResolver authActions(Map<String, RuntimeException> failures) {
        return TagResolver.resolver("auth", (arguments, context) -> {
            String action = arguments.popOr("Для тега <auth> требуется название действия").value();
            if ("open_dialog".equalsIgnoreCase(action)) {
                return Tag.styling(
                    ClickEvent.custom(Key.key("pnauth", "open_dialog"), BinaryTagHolder.binaryTagHolder("{}"))
                );
            }
            IllegalArgumentException failure = new IllegalArgumentException(
                "Неизвестное действие pnAuth 'auth:" + action + "'. Доступные действия: " + AVAILABLE_AUTH_ACTIONS + "."
            );
            failures.putIfAbsent(action, failure);
            return Tag.styling();
        });
    }

    private static Component deserializeActions(String source) {
        Map<String, RuntimeException> failures = new LinkedHashMap<>();
        try {
            return MINI_MESSAGE.deserialize(source, authActions(failures));
        } finally {
            // MiniMessage can resolve one tag repeatedly and absorb resolver exceptions.
            PnLogger active = logger;
            if (active != null) {
                for (RuntimeException failure : failures.values()) {
                    String message = failure.getMessage();
                    active.warning(message != null ? message : "", failure);
                }
            }
        }
    }

    public static Component deserialize(String value, MessageFormat format) {
        String source = value != null ? value : "";
        try {
            // pnAuth actions are an explicit MiniMessage extension and remain portable
            // even when ordinary chat messages use LEGACY, JSON or PLAIN.
            if (source.toLowerCase(Locale.ROOT).contains("<auth:")) {
                return deserializeActions(source);
            }
            MessageFormat selected = format != null ? format : MessageFormat.LEGACY;
            return switch (selected) {
                case LEGACY -> LEGACY.deserialize(source);
                case MINI_MESSAGE -> MINI_MESSAGE.deserialize(source);
                case JSON -> GSON.deserialize(source);
                case PLAIN -> Component.text(source);
            };
        } catch (RuntimeException exception) {
            if (source.toLowerCase(Locale.ROOT).contains("<auth:")) {
                PnLogger active = logger;
                if (active != null) {
                    active.warning("[pnAuth] Не удалось разобрать действие в сообщении: " + exception.getMessage(), exception);
                }
            }
            // Ошибка в пользовательском шаблоне не должна ломать обработчик события прокси.
            return Component.text(MessageRenderers.toLegacy(source, format));
        }
    }

    public static String serializeJson(Component component) {
        return GSON.serialize(component != null ? component : Component.empty());
    }

    /** Строка с нативным legacy-символом Minecraft §. Hover/click в строковом формате не представимы. */
    public static String serializeLegacySection(Component component) {
        return LEGACY_SECTION.serialize(component != null ? component : Component.empty());
    }

    /** Строка с удобным для YAML символом {@code &}, включая HEX-последовательности. */
    public static String serializeLegacyAmpersand(Component component) {
        return LEGACY.serialize(component != null ? component : Component.empty());
    }

    /** Видимый текст без цветов и событий — для логов и внешних мессенджеров. */
    public static String serializePlain(Component component) {
        return PLAIN.serialize(component != null ? component : Component.empty());
    }
}
