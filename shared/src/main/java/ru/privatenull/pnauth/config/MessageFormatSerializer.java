package ru.privatenull.pnauth.config;

import org.pnfolder.pnlibrary.api.config.ConfigSerializationContext;
import org.pnfolder.pnlibrary.api.config.ConfigSerializer;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.message.MessageFormat;

/** Converts the human-readable YAML value into the strongly typed runtime format. */
public class MessageFormatSerializer implements ConfigSerializer<MessageFormat> {
    private final PnLogger logger;

    public MessageFormatSerializer() {
        this(null);
    }

    public MessageFormatSerializer(PnLogger logger) {
        this.logger = logger;
    }

    @Override
    public Object serialize(MessageFormat value, ConfigSerializationContext context) {
        return value.name();
    }

    @Override
    public MessageFormat deserialize(Object value, ConfigSerializationContext context) {
        if (!(value instanceof String text)) {
            throw new IllegalArgumentException("Expected a message format name");
        }
        try {
            return MessageFormat.parse(text);
        } catch (IllegalArgumentException ignored) {
            if (logger != null) {
                logger.warning(
                    "[pnAuth] Некорректное значение messages.format: '" + value + "'. "
                        + "Используется безопасное значение MINI_MESSAGE. Допустимо: LEGACY, MINI_MESSAGE, JSON, PLAIN."
                );
            }
            return MessageFormat.MINI_MESSAGE;
        }
    }
}
