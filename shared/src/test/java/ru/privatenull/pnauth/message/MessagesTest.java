package ru.privatenull.pnauth.message;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Modifier;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.AuthMessagesYamlConfig;

/** {@link Messages} и встроенные тексты не расходятся: у каждого текста есть константа и наоборот. */
class MessagesTest {
    @Test
    void constantsMatchBuiltInTexts() throws IllegalAccessException {
        Set<String> constants = new TreeSet<>();
        collect(Messages.class, constants);
        Set<String> texts = new TreeSet<>(AuthMessagesYamlConfig.forLocale("ru").toFlatMap().keySet());
        texts.addAll(AuthMessagesYamlConfig.forLocale("en").toFlatMap().keySet());
        assertEquals(texts, constants);
    }

    private static void collect(Class<?> type, Set<String> into) throws IllegalAccessException {
        for (var field : type.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) && field.getType() == Message.class) {
                into.add(((Message) field.get(null)).key());
            }
        }
        for (Class<?> nested : type.getDeclaredClasses()) {
            collect(nested, into);
        }
    }
}
