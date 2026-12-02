package ru.privatenull.pnauth.hub.client.wire;

import ru.privatenull.pnauth.api.TotpSetup;

import java.util.Collections;
import java.util.List;

public class HubTotpResult {
    public String status = "";
    public String secret;
    public String provisioningUri;
    public List<String> recoveryCodes = Collections.emptyList();

    public TotpSetup setup() {
        if (secret == null || provisioningUri == null) {
            return null;
        }
        return new TotpSetup(secret, provisioningUri, recoveryCodes != null ? recoveryCodes : Collections.emptyList());
    }
}
