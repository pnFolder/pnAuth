package ru.privatenull.pnauth.api;

import org.pnfolder.pnlibrary.api.events.bus.EventScope;

/** Exposes the {@link EventScope} used to subscribe to pnAuth domain events. */
public interface AuthEventApi {
    /** Returns the pnAuth event bus scope. */
    EventScope events();
}
