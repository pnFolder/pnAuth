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
    "pnAuth: капча до пароля.",
    "Проверить: включить и зайти.",
    "Связано: accounts.yml.",
})
public class CaptchaYml {
    public LoginMethodsFile.Captcha CAPTCHA = new LoginMethodsFile().CAPTCHA;

    public CaptchaTexts MESSAGES = new CaptchaTexts();

    /** Файл на нужном языке: настройки одни и те же, меняются только тексты. */
    public static CaptchaYml of(String locale) {
        CaptchaYml file = new CaptchaYml();
        if (!"ru".equals(locale)) {
            file.MESSAGES.english();
        }
        return file;
    }
}
