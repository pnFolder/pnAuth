package ru.privatenull.pnauth.event;

import java.util.UUID;

public abstract class UserAuthEvent extends AuthEvent {
    public abstract UUID uniqueId();

    public abstract String username();
}
