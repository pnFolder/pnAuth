package ru.privatenull.pnauth.event;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.pnfolder.pnlibrary.api.events.ResultedEvent;
import ru.privatenull.pnauth.extension.AuthOperationContext;

/**
 * Cancellable event fired before pnAuth executes an admission check, proxy access check
 * (command, chat, server transfer), or guarded account/session operation.
 *
 * <p>Listeners can call {@link #cancel()} or {@link #cancel(String)} to reject the operation
 * before it proceeds, or {@link #allow()} to explicitly permit it.
 */
public class PreAuthOperationEvent extends ResultedEvent<ResultedEvent.ComponentResult> {
    private final AuthOperationContext context;
    private ComponentResult decision = ComponentResult.allowed();

    public PreAuthOperationEvent(AuthOperationContext context) {
        this.context = context;
    }

    /** Returns details about the operation, phase, and player being evaluated. */
    public AuthOperationContext context() {
        return context;
    }

    @Override
    public ComponentResult getResult() {
        return decision;
    }

    @Override
    public void setResult(ComponentResult result) {
        this.decision = result;
    }

    /** Returns {@code true} if a listener cancelled this operation. */
    public boolean cancelled() {
        return !decision.isAllowed();
    }

    /** Cancels the operation without a custom reason message. */
    public void cancel() {
        cancel(null);
    }

    /** Cancels the operation with a plain-text reason message. */
    public void cancel(String reason) {
        setResult(ComponentResult.denied(Component.text(reason != null ? reason : "")));
    }

    /** Explicitly marks the operation as allowed. */
    public void allow() {
        setResult(ComponentResult.allowed());
    }

    /** Returns the plain-text cancellation reason if denied, or {@code null} otherwise. */
    public String cancellationReason() {
        Component reason = decision.getReason();
        return reason != null ? PlainTextComponentSerializer.plainText().serialize(reason) : null;
    }
}
