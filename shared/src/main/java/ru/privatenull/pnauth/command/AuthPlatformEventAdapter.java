package ru.privatenull.pnauth.command;

import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.events.listener.EventSubscription;
import ru.privatenull.pnauth.event.BroadcastRequestedEvent;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.event.UserLoggedOutEvent;
import ru.privatenull.pnauth.event.UserUnregisteredEvent;

import java.util.List;

/** Converts shared domain events into the small set of unavoidable proxy side effects. */
public class AuthPlatformEventAdapter implements AutoCloseable {
    private final List<EventSubscription> subscriptions;

    public AuthPlatformEventAdapter(EventScope events, AuthPlatformBridge platform) {
        this.subscriptions = List.of(
            events.subscribe(UserAuthenticatedEvent.class, event -> {
                if (event.cause() == UserAuthenticatedEvent.Cause.SESSION
                    || event.cause() == UserAuthenticatedEvent.Cause.PREMIUM) {
                    platform.instantly(event.uniqueId());
                }
                platform.authenticated(event.uniqueId(), event.cause() == UserAuthenticatedEvent.Cause.REGISTER);
            }),
            events.subscribe(UserLoggedOutEvent.class, event -> platform.loggedOut(event.uniqueId())),
            events.subscribe(UserUnregisteredEvent.class, event -> platform.accountDeleted(event.uniqueId())),
            events.subscribe(BroadcastRequestedEvent.class, event -> platform.broadcast(event.message()))
        );
    }

    @Override
    public void close() {
        subscriptions.forEach(EventSubscription::close);
    }
}
