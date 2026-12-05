package ru.privatenull.pnauth.config.layout;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.texts.Texts;
import ru.privatenull.pnauth.message.Message;

class FeatureFilesTest {
    private static List<String> keys(String locale) {
        List<String> keys = new ArrayList<>();
        for (Object messages : List.of(ConfigYml.of(locale).MESSAGES, PasswordYml.of(locale).MESSAGES,
                SessionYml.of(locale).MESSAGES, TwoFactorYml.of(locale).MESSAGES, ScreenYml.of(locale).MESSAGES,
                MessengersCommonYml.of(locale).MESSAGES, PasswordsYml.of(locale).MESSAGES,
                CaptchaYml.of(locale).MESSAGES, AccountsYml.of(locale).MESSAGES, AdminYml.of(locale).MESSAGES,
                PremiumYml.of(locale).MESSAGES)) {
            keys.addAll(Texts.valuesOf(messages).keySet());
        }
        return keys;
    }

    @Test
    void everyTextKeyHasExactlyOneFile() {
        List<String> declared = Texts.all().stream().map(Message::key).toList();
        for (String locale : List.of("ru", "en")) {
            List<String> keys = keys(locale);
            assertEquals(new TreeSet<>(declared), new TreeSet<>(keys));
            assertEquals(declared.size(), keys.size(), "текст лежит в двух файлах");
        }
    }
}
