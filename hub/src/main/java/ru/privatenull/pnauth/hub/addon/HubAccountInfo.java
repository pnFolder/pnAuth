package ru.privatenull.pnauth.hub.addon;

import java.util.UUID;

/** Read-only summary of a registered account exposed to Hub addons without credential hashes or TOTP secrets. */
public record HubAccountInfo(
        UUID uniqueId,
        String username,
        String realName,
        boolean premium,
        boolean totpEnabled
) {
}
