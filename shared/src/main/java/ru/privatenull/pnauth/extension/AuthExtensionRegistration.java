package ru.privatenull.pnauth.extension;

@FunctionalInterface
public interface AuthExtensionRegistration extends AutoCloseable {
    @Override
    void close();
}
