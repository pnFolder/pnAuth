package ru.privatenull.pnauth.api;

/**
 * Temporary blocks on a player or IP, in seconds left; 0 means no block of that kind.
 *
 * @param rejoinSeconds rejoin delay of the nickname
 * @param lockoutSeconds login lockout of the account after too many wrong passwords or 2FA codes
 * @param banSeconds temporary ban of the IP (the player's last IP when a nickname is given)
 */
public record AccessBlocks(long rejoinSeconds, long lockoutSeconds, long banSeconds) {
    public static final AccessBlocks NONE = new AccessBlocks(0, 0, 0);

    public boolean any() {
        return rejoinSeconds > 0 || lockoutSeconds > 0 || banSeconds > 0;
    }
}
