package ru.privatenull.pnauth.api;

import ru.privatenull.pnauth.extension.AuthExtensionRegistry;

/** Exposes the {@link AuthExtensionRegistry} for registering policy hooks and handling verification tickets. */
public interface AuthExtensionApi {
    /** Returns the active policy extension registry. */
    AuthExtensionRegistry extensions();
}
