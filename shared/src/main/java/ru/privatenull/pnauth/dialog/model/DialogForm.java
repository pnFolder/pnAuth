package ru.privatenull.pnauth.dialog.model;

import net.kyori.adventure.text.Component;
import org.pnfolder.pnlibrary.api.audience.OnlinePlayer;
import ru.privatenull.pnauth.dialog.DialogHandle;
import ru.privatenull.pnauth.dialog.PlayerDialog;
import ru.privatenull.pnauth.dialog.PlayerDialogs;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * High-level native form API. Transport identifiers are generated per display and button
 * responses are routed directly to their handlers.
 */
public final class DialogForm {
    private final DialogLayout layout;
    private final List<Button> buttons;
    private final int columns;
    private final Consumer<DialogResponse> closeHandler;

    private DialogForm(Builder builder) {
        this.layout = new DialogLayout(
                builder.title,
                builder.externalTitle,
                builder.body,
                builder.inputs,
                builder.canCloseWithEscape,
                builder.pause,
                builder.afterAction
        );
        this.buttons = List.copyOf(builder.buttons);
        this.columns = builder.columns;
        this.closeHandler = builder.closeHandler;
    }

    public DialogLayout layout() {
        return layout;
    }

    public List<Button> buttons() {
        return buttons;
    }

    public int columns() {
        return columns;
    }

    public Consumer<DialogResponse> closeHandler() {
        return closeHandler;
    }

    public DialogHandle show(PlayerDialogs dialogs, OnlinePlayer player) {
        String token = UUID.randomUUID().toString().replace("-", "");
        Map<String, Consumer<DialogResponse>> handlers = new LinkedHashMap<>();
        List<DialogButton> materialized = new ArrayList<>(buttons.size());
        for (int index = 0; index < buttons.size(); index++) {
            Button button = buttons.get(index);
            String actionId = "pnauth:form_" + token + "_" + index;
            handlers.put(actionId, button.handler());
            materialized.add(new DialogButton(
                    button.label(),
                    button.tooltip(),
                    button.width(),
                    new DialogAction.DynamicCustom(actionId, Map.of())
            ));
        }
        PlayerDialog dialog = new PlayerDialog(
                "pnauth:form_" + token,
                layout,
                new DialogType.MultiAction(materialized, null, columns)
        );
        DialogHandle handle = dialogs.show(player, dialog);
        handle.onResponse(response -> {
            if (response.closed()) {
                if (closeHandler != null) {
                    closeHandler.accept(response);
                }
                return;
            }
            Consumer<DialogResponse> handler = handlers.get(response.action());
            if (handler != null) {
                handler.accept(response);
            }
        });
        return handle;
    }

    public static Builder builder(Component title) {
        return new Builder(title);
    }

    public record Button(Component label, Component tooltip, int width, Consumer<DialogResponse> handler) {
    }

    public static final class Builder {
        private final Component title;
        private Component externalTitle;
        private final List<DialogBody> body = new ArrayList<>();
        private final List<DialogInput> inputs = new ArrayList<>();
        private final List<Button> buttons = new ArrayList<>();
        private boolean canCloseWithEscape = true;
        private boolean pause = false;
        private DialogLayout.AfterAction afterAction = DialogLayout.AfterAction.CLOSE;
        private int columns = 1;
        private Consumer<DialogResponse> closeHandler;

        public Builder(Component title) {
            this.title = title;
        }

        public Component title() {
            return title;
        }

        public Component externalTitle() {
            return externalTitle;
        }

        public List<DialogBody> body() {
            return body;
        }

        public List<DialogInput> inputs() {
            return inputs;
        }

        public boolean canCloseWithEscape() {
            return canCloseWithEscape;
        }

        public boolean pause() {
            return pause;
        }

        public DialogLayout.AfterAction afterAction() {
            return afterAction;
        }

        public int columns() {
            return columns;
        }

        public Consumer<DialogResponse> closeHandler() {
            return closeHandler;
        }

        public Builder externalTitle(Component value) {
            this.externalTitle = value;
            return this;
        }

        public Builder body(Component content, int width) {
            body.add(new DialogBody.PlainMessage(content, width));
            return this;
        }

        public Builder input(DialogInput input) {
            inputs.add(input);
            return this;
        }

        public Builder text(String id, Component label, int maximumLength, int width) {
            return input(new DialogInput.Text(id, label, true, "", maximumLength, width, null));
        }

        public Builder toggle(String id, Component label, boolean initialValue) {
            return input(new DialogInput.Toggle(id, label, initialValue, null, null));
        }

        public Builder button(Component label, Consumer<DialogResponse> handler) {
            return button(label, Component.empty(), 150, handler);
        }

        public Builder button(Component label, Component tooltip, int width, Consumer<DialogResponse> handler) {
            buttons.add(new Button(label, tooltip != null ? tooltip : Component.empty(), width, handler));
            return this;
        }

        public Builder onClose(Consumer<DialogResponse> handler) {
            this.closeHandler = handler;
            return this;
        }

        public Builder columns(int value) {
            this.columns = value;
            return this;
        }

        public Builder canCloseWithEscape(boolean value) {
            this.canCloseWithEscape = value;
            return this;
        }

        public Builder pause(boolean value) {
            this.pause = value;
            return this;
        }

        public Builder afterAction(DialogLayout.AfterAction value) {
            this.afterAction = value;
            return this;
        }

        public DialogForm build() {
            if (buttons.isEmpty()) {
                throw new IllegalStateException("A form must contain at least one button");
            }
            if (columns < 1) {
                throw new IllegalStateException("Form columns must be positive");
            }
            return new DialogForm(this);
        }
    }
}
