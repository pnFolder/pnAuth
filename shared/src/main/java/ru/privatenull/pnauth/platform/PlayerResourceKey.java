package ru.privatenull.pnauth.platform;

import java.util.Objects;
import java.util.UUID;

/** Shared identity for every named resource owned by a player. */
public final class PlayerResourceKey {
    public final UUID playerId;
    public final String name;

    public PlayerResourceKey(UUID playerId, String resourceId) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        if (resourceId == null || resourceId.isBlank()) {
            throw new IllegalArgumentException("resourceId");
        }
        this.name = resourceId;
    }

    public UUID playerId() {
        return playerId;
    }

    public String resourceId() {
        return name;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PlayerResourceKey key)) {
            return false;
        }
        return playerId.equals(key.playerId) && name.equals(key.name);
    }

    @Override
    public int hashCode() {
        return 31 * playerId.hashCode() + name.hashCode();
    }

    @Override
    public String toString() {
        return "PlayerResourceKey(playerId=" + playerId + ", name=" + name + ")";
    }
}
