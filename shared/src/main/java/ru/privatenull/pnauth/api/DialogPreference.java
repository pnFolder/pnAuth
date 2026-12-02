package ru.privatenull.pnauth.api;

/**
 * Player preference controlling whether packet-based authentication dialogs or chat commands are used.
 */
public enum DialogPreference {
    /** Automatically use dialogs when supported by the client protocol and platform. */
    AUTO,
    /** Prefer packet-based dialogs whenever supported. */
    ENABLED,
    /** Always fall back to chat commands instead of dialogs. */
    DISABLED
}
