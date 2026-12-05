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
    "pnAuth: как выглядит вход — этапы, окна, боссбар, фигуры.",
    "Проверить: зайти на сервер; фигуры — /pnauth figures.",
    "Связано: login/password.yml — время на вход.",
    "Вход этапами (раздел messages.steps): любую строку можно переписать, это обычный MiniMessage.",
    "steps.bar.text — боссбар: {player}, {step}, {hint}, {number}, {total}, {clock}, {time}, {steps}.",
    "steps.bar.error — боссбар при ошибке: {error}, {advice}, {clock}, {time}, {player}.",
    "steps.card — строки в чате: {step}, {hint}, {error}, {advice}, {text}.",
    "steps.screen — надпись по центру: {step}, {hint}; при ошибке {error}, {advice}.",
})
public class ScreenYml {
    public MainFile.Interface INTERFACE = new MainFile().INTERFACE;

    public FiguresFile FIGURES = new FiguresFile();

    public LoginTexts MESSAGES = new LoginTexts();

    /** Файл на нужном языке: настройки одни и те же, меняются только тексты. */
    public static ScreenYml of(String locale) {
        ScreenYml file = new ScreenYml();
        if (!"ru".equals(locale)) {
            file.MESSAGES.english();
        }
        return file;
    }
}
