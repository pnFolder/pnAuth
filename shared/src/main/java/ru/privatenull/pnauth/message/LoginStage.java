package ru.privatenull.pnauth.message;

import ru.privatenull.pnauth.config.Config;

/** Этап входа и его тексты {@code steps.<этап>.*}. */
public enum LoginStage {
    CAPTCHA(Config.TEXTS.LOGIN.STEPS.CAPTCHA.NAME, Config.TEXTS.LOGIN.STEPS.CAPTCHA.DONE, Config.TEXTS.LOGIN.STEPS.CAPTCHA.SHORT,
        Config.TEXTS.LOGIN.STEPS.CAPTCHA.HINT,
        Config.TEXTS.LOGIN.STEPS.CAPTCHA.HINT_COMMAND),
    REGISTER(Config.TEXTS.LOGIN.STEPS.REGISTER.NAME, Config.TEXTS.LOGIN.STEPS.REGISTER.DONE, Config.TEXTS.LOGIN.STEPS.REGISTER.SHORT,
        Config.TEXTS.LOGIN.STEPS.REGISTER.HINT,
        Config.TEXTS.LOGIN.STEPS.REGISTER.HINT_COMMAND),
    REPEAT(Config.TEXTS.LOGIN.STEPS.REPEAT.NAME, Config.TEXTS.LOGIN.STEPS.REPEAT.DONE, Config.TEXTS.LOGIN.STEPS.REPEAT.SHORT,
        Config.TEXTS.LOGIN.STEPS.REPEAT.HINT,
        Config.TEXTS.LOGIN.STEPS.REPEAT.HINT_COMMAND),
    LOGIN(Config.TEXTS.LOGIN.STEPS.LOGIN.NAME, Config.TEXTS.LOGIN.STEPS.LOGIN.DONE, Config.TEXTS.LOGIN.STEPS.LOGIN.SHORT, Config.TEXTS.LOGIN.STEPS.LOGIN.HINT,
        Config.TEXTS.LOGIN.STEPS.LOGIN.HINT_COMMAND),
    TOTP(Config.TEXTS.LOGIN.STEPS.TOTP.NAME, Config.TEXTS.LOGIN.STEPS.TOTP.DONE, Config.TEXTS.LOGIN.STEPS.TOTP.SHORT, Config.TEXTS.LOGIN.STEPS.TOTP.HINT,
        Config.TEXTS.LOGIN.STEPS.TOTP.HINT_COMMAND),
    JOIN(Config.TEXTS.LOGIN.STEPS.JOIN.NAME, Config.TEXTS.LOGIN.STEPS.JOIN.DONE, Config.TEXTS.LOGIN.STEPS.JOIN.SHORT, Config.TEXTS.LOGIN.STEPS.JOIN.HINT,
        Config.TEXTS.LOGIN.STEPS.JOIN.HINT_COMMAND);

    private final Message title;
    private final Message done;
    private final Message shortName;
    private final Message hint;
    private final Message hintCommand;

    LoginStage(Message title, Message done, Message shortName, Message hint, Message hintCommand) {
        this.title = title;
        this.done = done;
        this.shortName = shortName;
        this.hint = hint;
        this.hintCommand = hintCommand;
    }

    public Message title() {
        return title;
    }

    public Message done() {
        return done;
    }

    public Message shortName() {
        return shortName;
    }

    public Message hint() {
        return hint;
    }

    public Message hintCommand() {
        return hintCommand;
    }
}
