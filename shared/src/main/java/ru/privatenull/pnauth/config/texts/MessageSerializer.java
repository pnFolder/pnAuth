package ru.privatenull.pnauth.config.texts;

import org.pnfolder.pnlibrary.api.config.ConfigLines;
import org.pnfolder.pnlibrary.api.config.ConfigSerializationContext;
import org.pnfolder.pnlibrary.api.config.ConfigSerializer;
import ru.privatenull.pnauth.message.Message;

/** Поле-текст в файле: строка, список строк или число, как у любой другой настройки. */
public final class MessageSerializer implements ConfigSerializer<Message> {
    @Override
    public Object serialize(Message message, ConfigSerializationContext context) {
        Object value = message.value();
        return value instanceof String text ? ConfigLines.of(text).toYaml() : value;
    }

    @Override
    public Message deserialize(Object value, ConfigSerializationContext context) {
        return Message.of(value);
    }
}
