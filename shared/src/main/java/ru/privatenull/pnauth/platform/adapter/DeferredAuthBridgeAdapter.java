package ru.privatenull.pnauth.platform.adapter;

import ru.privatenull.pnauth.command.AuthPlatformBridge;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A late-bound auth bridge for platform bootstraps.
 *
 * pnAuth bootstraps require a bridge instance early (to build command service and messages),
 * while some platforms can only create their concrete action handlers after the bootstrap is ready.
 *
 * This adapter removes repetitive "var actions + forwarding object" boilerplate in each runtime.
 */
public class DeferredAuthBridgeAdapter implements AuthPlatformBridge {
    private final AtomicReference<AuthPlatformBridge> delegateRef;

    public DeferredAuthBridgeAdapter() {
        this(AuthPlatformBridge.NONE);
    }

    public DeferredAuthBridgeAdapter(AuthPlatformBridge initial) {
        this.delegateRef = new AtomicReference<>(Objects.requireNonNull(initial, "initial"));
    }

    public void bind(AuthPlatformBridge delegate) {
        delegateRef.set(Objects.requireNonNull(delegate, "delegate"));
    }

    private AuthPlatformBridge delegate() {
        return delegateRef.get();
    }

    @Override
    public void authenticated(UUID uniqueId) {
        delegate().authenticated(uniqueId);
    }

    @Override
    public void authenticated(UUID uniqueId, boolean isRegistration) {
        delegate().authenticated(uniqueId, isRegistration);
    }

    @Override
    public void authenticated(String username) {
        delegate().authenticated(username);
    }

    @Override
    public void loggedOut(UUID uniqueId) {
        delegate().loggedOut(uniqueId);
    }

    @Override
    public void accountDeleted(UUID uniqueId) {
        delegate().accountDeleted(uniqueId);
    }

    @Override
    public void accountDeleted(String username) {
        delegate().accountDeleted(username);
    }

    @Override
    public void broadcast(String message) {
        delegate().broadcast(message);
    }
}
