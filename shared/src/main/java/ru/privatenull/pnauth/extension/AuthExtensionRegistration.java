package ru.privatenull.pnauth.extension;

/** Handle representing a registered policy hook or ticket listener; close to unregister. */
@FunctionalInterface
public interface AuthExtensionRegistration extends AutoCloseable {
    @Override
    void close();
}
