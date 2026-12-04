package ru.privatenull.pnauth.command;

/** Служебная команда кликов в чате (капча, смена вида, открытие диалога). Из Tab она скрыта. */
public final class UiCommand {
    public static final String NAME = "pnauthmenu";

    private UiCommand() {
    }

    /** Набрана ли эта служебная команда. */
    public static boolean matches(String commandLine) {
        return CommandRoots.isExactRoot(commandLine, NAME);
    }
}
