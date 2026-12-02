package ru.privatenull.pnauth.config

import org.pnfolder.pnlibrary.api.config.ConfigSerializationContext
import org.pnfolder.pnlibrary.api.config.ConfigSerializer
import org.pnfolder.pnlibrary.api.logging.PnLogger
import ru.privatenull.pnauth.message.MessageFormat

/** Converts the human-readable YAML value into the strongly typed runtime format. */
class MessageFormatSerializer(private val logger: PnLogger? = null) : ConfigSerializer<MessageFormat> {
    override fun serialize(value: MessageFormat, context: ConfigSerializationContext): Any = value.name

    override fun deserialize(value: Any?, context: ConfigSerializationContext): MessageFormat {
        require(value is String) { "Expected a message format name" }
        return try {
            MessageFormat.parse(value)
        } catch (_: IllegalArgumentException) {
            logger?.warning(
                "[pnAuth] Некорректное значение messages.format: '$value'. " +
                    "Используется безопасное значение MINI_MESSAGE. Допустимо: LEGACY, MINI_MESSAGE, JSON, PLAIN.",
            )
            MessageFormat.MINI_MESSAGE
        }
    }
}
