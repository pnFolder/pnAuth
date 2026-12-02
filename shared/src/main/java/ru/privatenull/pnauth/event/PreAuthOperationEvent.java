package ru.privatenull.pnauth.event;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.pnfolder.pnlibrary.api.events.ResultedEvent;
import ru.privatenull.pnauth.extension.AuthOperationContext;

public class PreAuthOperationEvent extends ResultedEvent<ResultedEvent.ComponentResult> {
    private final AuthOperationContext context;
    private ComponentResult decision = ComponentResult.allowed();

    public PreAuthOperationEvent(AuthOperationContext context) {
        this.context = context;
    }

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

    public boolean cancelled() {
        return !decision.isAllowed();
    }

    public void cancel() {
        cancel(null);
    }

    public void cancel(String reason) {
        setResult(ComponentResult.denied(Component.text(reason != null ? reason : "")));
    }

    public void allow() {
        setResult(ComponentResult.allowed());
    }

    public String cancellationReason() {
        Component reason = decision.getReason();
        return reason != null ? PlainTextComponentSerializer.plainText().serialize(reason) : null;
    }
}
