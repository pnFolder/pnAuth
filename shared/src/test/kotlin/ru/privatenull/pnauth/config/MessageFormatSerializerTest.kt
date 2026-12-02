package ru.privatenull.pnauth.config

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import ru.privatenull.pnauth.message.MessageFormat

class MessageFormatSerializerTest {
    private val serializer = MessageFormatSerializer()
    private val context = org.pnfolder.pnlibrary.api.config.ConfigSerializationContext(
        "messages.format",
        MessageFormat::class.java,
        MessageFormat::class.java,
        emptyList(),
        MessageFormat.MINI_MESSAGE,
    )

    @Test
    fun `deserializes supported names and aliases`() {
        assertEquals(MessageFormat.MINI_MESSAGE, serializer.deserialize("mini-message", context))
        assertEquals(MessageFormat.JSON, serializer.deserialize("JSON", context))
    }

    @Test
    fun `falls back to the safe default for an invalid value`() {
        assertEquals(MessageFormat.MINI_MESSAGE, serializer.deserialize("something-broken", context))
    }

    @Test
    fun `serializes enum as a stable yaml value`() {
        assertEquals("PLAIN", serializer.serialize(MessageFormat.PLAIN, context))
    }
}
