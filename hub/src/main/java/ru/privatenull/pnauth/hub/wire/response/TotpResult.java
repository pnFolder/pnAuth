package ru.privatenull.pnauth.hub.wire.response;

import java.util.Collections;
import java.util.List;

public record TotpResult(
        String status,
        String secret,
        String provisioningUri,
        List<String> recoveryCodes
) {
    public TotpResult(String status) {
        this(status, null, null, Collections.emptyList());
    }

    public TotpResult(String status, String secret, String provisioningUri) {
        this(status, secret, provisioningUri, Collections.emptyList());
    }
}
