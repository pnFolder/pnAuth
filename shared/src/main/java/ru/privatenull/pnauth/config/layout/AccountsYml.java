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
    "pnAuth: аккаунты на один IP, ник, перезаход.",
    "Проверить: /pnauth ip <адрес>.",
    "Связано: passwords.yml.",
})
public class AccountsYml {
    public SecurityFile.RejoinDelay REJOIN_DELAY = new SecurityFile().REJOIN_DELAY;

    public SecurityFile.Nickname NICKNAME = new SecurityFile().NICKNAME;

    public SecurityFile.AccountsPerIp ACCOUNTS_PER_IP = new SecurityFile().ACCOUNTS_PER_IP;

    public Messages MESSAGES = new Messages();

    public static final class Messages {
        public SecurityTexts.Access ACCESS = new SecurityTexts().ACCESS;

        void english() {
            SecurityTexts texts = new SecurityTexts();
            texts.english();
            ACCESS = texts.ACCESS;
        }
    }

    /** Файл на нужном языке: настройки одни и те же, меняются только тексты. */
    public static AccountsYml of(String locale) {
        AccountsYml file = new AccountsYml();
        if (!"ru".equals(locale)) {
            file.MESSAGES.english();
        }
        return file;
    }
}
