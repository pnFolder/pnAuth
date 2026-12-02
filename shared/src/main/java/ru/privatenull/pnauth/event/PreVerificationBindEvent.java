package ru.privatenull.pnauth.event;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.pnfolder.pnlibrary.api.events.ResultedEvent;
import ru.privatenull.pnauth.verification.VerificationBinding;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Fired before binding or switching a player's active verification provider.
 * Listeners may cancel the operation with an optional reason.
 */
public class PreVerificationBindEvent extends ResultedEvent<ResultedEvent.ComponentResult> {
    private final UUID uniqueId;
    private final String providerId;
    private final String target;
    private final Map<String, String> metadata;
    private final VerificationBinding previousBinding;
    private ComponentResult decision = ComponentResult.allowed();

    public PreVerificationBindEvent(
            UUID uniqueId,
            String providerId,
            String target,
            Map<String, String> metadata,
            VerificationBinding previousBinding
    ) {
        this.uniqueId = uniqueId;
        this.providerId = providerId;
        this.target = target;
        this.metadata = metadata != null
                ? Collections.unmodifiableMap(new LinkedHashMap<>(metadata))
                : Map.of();
        this.previousBinding = previousBinding;
    }

    public UUID uniqueId() {
        return uniqueId;
    }

    public String providerId() {
        return providerId;
    }

    public String target() {
        return target;
    }

    public Map<String, String> metadata() {
        return metadata;
    }

    public Optional<VerificationBinding> previousBinding() {
        return Optional.ofNullable(previousBinding);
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
