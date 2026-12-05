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
    "pnAuth: вход по лицензии Minecraft без пароля.",
    "Проверить: /pnauth info <ник>.",
    "Связано: login/password.yml.",
})
public class PremiumYml {
    public LoginMethodsFile.Premium PREMIUM = new LoginMethodsFile().PREMIUM;

    public Commands COMMANDS = new Commands();

    public static final class Commands {
        public CommandsFile.Command PREMIUM = new CommandsFile().PREMIUM;
    }

    public PremiumTexts MESSAGES = new PremiumTexts();

    /** Файл на нужном языке: настройки одни и те же, меняются только тексты. */
    public static PremiumYml of(String locale) {
        PremiumYml file = new PremiumYml();
        if (!"ru".equals(locale)) {
            file.MESSAGES.english();
        }
        return file;
    }
}
