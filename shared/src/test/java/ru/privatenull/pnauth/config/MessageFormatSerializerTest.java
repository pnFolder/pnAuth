package ru.privatenull.pnauth.config;

import org.junit.jupiter.api.Test;
import org.pnfolder.pnlibrary.api.config.ConfigSerializationContext;
import ru.privatenull.pnauth.message.MessageFormat;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MessageFormatSerializerTest {
    private final MessageFormatSerializer serializer = new MessageFormatSerializer();
    private final ConfigSerializationContext context = new ConfigSerializationContext(
            "messages.format",
            MessageFormat.class,
            MessageFormat.class,
            List.of(),
            MessageFormat.MINI_MESSAGE
    );

    @Test
    void deserializesSupportedNamesAndAliases() {
        assertEquals(MessageFormat.MINI_MESSAGE, serializer.deserialize("mini-message", context));
        assertEquals(MessageFormat.JSON, serializer.deserialize("JSON", context));
    }

    @Test
    void fallsBackToTheSafeDefaultForAnInvalidValue() {
        assertEquals(MessageFormat.MINI_MESSAGE, serializer.deserialize("something-broken", context));
    }

    @Test
    void serializesEnumAsAStableYamlValue() {
        assertEquals("PLAIN", serializer.serialize(MessageFormat.PLAIN, context));
    }
}
