package ru.privatenull.pnauth.api;

import ru.privatenull.pnauth.message.AuthMessages;

/** Exposes the configured {@link AuthMessages} bundle to extensions and addons. */
public interface AuthMessagesApi {
    /** Returns the active localized auth messages bundle. */
    AuthMessages messages();
}
