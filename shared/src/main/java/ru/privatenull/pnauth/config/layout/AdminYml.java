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
    "pnAuth: админские ответы и журналы.",
    "Проверить: /pnauth.",
    "Связано: config.yml.",
})
public class AdminYml {
    public MainFile.Logs LOGS = new MainFile().LOGS;

    public AdminTexts MESSAGES = new AdminTexts();

    /** Файл на нужном языке: настройки одни и те же, меняются только тексты. */
    public static AdminYml of(String locale) {
        AdminYml file = new AdminYml();
        if (!"ru".equals(locale)) {
            file.MESSAGES.english();
        }
        return file;
    }
}
