package ru.privatenull.pnauth.config.settings;

import java.time.Duration;

/**
 * Задержка перезахода: сколько ждать нику, прежде чем зайти снова.
 *
 * @param afterUnfinishedLogin если игрок вышел, так и не войдя в аккаунт (кик по таймауту, выход с экрана входа)
 * @param afterPlay если игрок вышел после обычной игры; защищает от дюпов через перезаход
 */
public record RejoinSettings(Duration afterUnfinishedLogin, Duration afterPlay) {
    public static final RejoinSettings OFF = new RejoinSettings(Duration.ZERO, Duration.ZERO);

    public RejoinSettings {
        afterUnfinishedLogin = afterUnfinishedLogin == null || afterUnfinishedLogin.isNegative() ? Duration.ZERO : afterUnfinishedLogin;
        afterPlay = afterPlay == null || afterPlay.isNegative() ? Duration.ZERO : afterPlay;
    }

    public static RejoinSettings ofSeconds(int afterUnfinishedLogin, int afterPlay) {
        return new RejoinSettings(Duration.ofSeconds(Math.max(0, afterUnfinishedLogin)), Duration.ofSeconds(Math.max(0, afterPlay)));
    }
}
