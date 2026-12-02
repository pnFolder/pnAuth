package ru.privatenull.pnauth.dialog.model;

import net.kyori.adventure.text.Component;

import java.util.List;

/** Fields shared by every vanilla dialog type. */
public record DialogLayout(
        Component title,
        Component externalTitle,
        List<DialogBody> body,
        List<DialogInput> inputs,
        boolean canCloseWithEscape,
        boolean pause,
        AfterAction afterAction
) {
    public DialogLayout {
        if (body == null) {
            body = List.of();
        }
        if (inputs == null) {
            inputs = List.of();
        }
        if (afterAction == null) {
            afterAction = AfterAction.CLOSE;
        }
    }

    public DialogLayout(Component title) {
        this(title, title, List.of(), List.of(), true, false, AfterAction.CLOSE);
    }

    public DialogLayout(Component title, Component externalTitle) {
        this(title, externalTitle, List.of(), List.of(), true, false, AfterAction.CLOSE);
    }

    public DialogLayout(Component title, Component externalTitle, List<DialogBody> body) {
        this(title, externalTitle, body, List.of(), true, false, AfterAction.CLOSE);
    }

    public DialogLayout(
            Component title,
            Component externalTitle,
            List<DialogBody> body,
            List<DialogInput> inputs
    ) {
        this(title, externalTitle, body, inputs, true, false, AfterAction.CLOSE);
    }

    public DialogLayout(
            Component title,
            Component externalTitle,
            List<DialogBody> body,
            List<DialogInput> inputs,
            boolean canCloseWithEscape
    ) {
        this(title, externalTitle, body, inputs, canCloseWithEscape, false, AfterAction.CLOSE);
    }

    public DialogLayout(
            Component title,
            Component externalTitle,
            List<DialogBody> body,
            List<DialogInput> inputs,
            boolean canCloseWithEscape,
            boolean pause
    ) {
        this(title, externalTitle, body, inputs, canCloseWithEscape, pause, AfterAction.CLOSE);
    }

    public enum AfterAction {
        CLOSE,
        NONE,
        WAIT_FOR_RESPONSE
    }
}
