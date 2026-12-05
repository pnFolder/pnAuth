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
    "pnAuth: вход без пароля по IP.",
    "Проверить: войти, выйти и зайти снова.",
    "Связано: login/password.yml.",
})
public class SessionYml {
    public LoginMethodsFile.Session SESSION = new LoginMethodsFile().SESSION;

    public Messages MESSAGES = new Messages();

    public static final class Messages {
        public SessionTexts.Session SESSION = new SessionTexts().SESSION;

        void english() {
            SessionTexts texts = new SessionTexts();
            texts.english();
            SESSION = texts.SESSION;
        }
    }

    /** Файл на нужном языке: настройки одни и те же, меняются только тексты. */
    public static SessionYml of(String locale) {
        SessionYml file = new SessionYml();
        if (!"ru".equals(locale)) {
            file.MESSAGES.english();
        }
        return file;
    }
}
