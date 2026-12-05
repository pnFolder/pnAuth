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
    "pnAuth: 2FA — код из приложения.",
    "Проверить: /totp.",
    "Связано: messengers — подтверждение входа в боте.",
})
public class TwoFactorYml {
    public LoginMethodsFile.Totp TOTP = new LoginMethodsFile().TOTP;

    public Commands COMMANDS = new Commands();

    public static final class Commands {
        public CommandsFile.Command TOTP = new CommandsFile().TOTP;
    }

    public TwoFactorTexts MESSAGES = new TwoFactorTexts();

    /** Файл на нужном языке: настройки одни и те же, меняются только тексты. */
    public static TwoFactorYml of(String locale) {
        TwoFactorYml file = new TwoFactorYml();
        if (!"ru".equals(locale)) {
            file.MESSAGES.english();
        }
        return file;
    }
}
