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
    "pnAuth: регистрация и вход по паролю.",
    "Проверить: зайти новым ником и выполнить /register.",
    "Связано: protection/passwords.yml — каким может быть пароль.",
})
public class PasswordYml {
    public MainFile.Login LOGIN = new MainFile().LOGIN;

    public MainFile.BeforeLogin BEFORE_LOGIN = new MainFile().BEFORE_LOGIN;

    public Commands COMMANDS = new Commands();

    public static final class Commands {
        public CommandsFile.Command REGISTER = new CommandsFile().REGISTER;
        public CommandsFile.Command LOGIN = new CommandsFile().LOGIN;
        public CommandsFile.Command CHANGEPASSWORD = new CommandsFile().CHANGEPASSWORD;
        public CommandsFile.Command LOGOUT = new CommandsFile().LOGOUT;
        public CommandsFile.Command UNREGISTER = new CommandsFile().UNREGISTER;
    }

    public Messages MESSAGES = new Messages();

    public static final class Messages {
        public CommandTexts.Logout LOGOUT = new CommandTexts().LOGOUT;
        public CommandTexts.Unregister UNREGISTER = new CommandTexts().UNREGISTER;

        void english() {
            CommandTexts texts = new CommandTexts();
            texts.english();
            LOGOUT = texts.LOGOUT;
            UNREGISTER = texts.UNREGISTER;
        }
    }

    /** Файл на нужном языке: настройки одни и те же, меняются только тексты. */
    public static PasswordYml of(String locale) {
        PasswordYml file = new PasswordYml();
        if (!"ru".equals(locale)) {
            file.MESSAGES.english();
        }
        return file;
    }
}
