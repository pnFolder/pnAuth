package ru.privatenull.pnauth.config.layout;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.pnfolder.pnlibrary.api.config.ConfigComment;
import ru.privatenull.pnauth.config.files.*;
import ru.privatenull.pnauth.config.texts.*;
import ru.privatenull.pnauth.message.Message;
import ru.privatenull.pnauth.message.MessageFormat;
import ru.privatenull.pnauth.verification.bot.*;

@ConfigComment({
    "pnAuth: требования к паролю, попытки, хеширование.",
    "Проверить: поставить слабый пароль.",
    "Связано: login/password.yml.",
})
public class PasswordsYml {
    public SecurityFile.Password PASSWORD = new SecurityFile().PASSWORD;

    public SecurityFile.Attempts ATTEMPTS = new SecurityFile().ATTEMPTS;

    public SecurityFile.Hashing HASHING = new SecurityFile().HASHING;

    public Messages MESSAGES = new Messages();

    public static final class Messages {
        public SecurityTexts.Result RESULT = new SecurityTexts().RESULT;
        public SecurityTexts.Auth AUTH = new SecurityTexts().AUTH;

        void english() {
            SecurityTexts texts = new SecurityTexts();
            texts.english();
            RESULT = texts.RESULT;
            AUTH = texts.AUTH;
        }
    }

    /** Файл на нужном языке: настройки одни и те же, меняются только тексты. */
    public static PasswordsYml of(String locale) {
        PasswordsYml file = new PasswordsYml();
        if (!"ru".equals(locale)) {
            file.MESSAGES.english();
        }
        return file;
    }
}
