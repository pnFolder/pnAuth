package ru.privatenull.pnauth.hub.wire.response;

public record CredentialResult(
        String status,
        String uniqueId,
        String username,
        boolean premium,
        boolean totpEnabled,
        String lastIp,
        Long sessionAge
) {
    public CredentialResult(String status, String uniqueId, String username, boolean premium, boolean totpEnabled) {
        this(status, uniqueId, username, premium, totpEnabled, null, null);
    }

    public CredentialResult(String status) {
        this(status, null, null, false, false);
    }

    public CredentialResult(String status, String uniqueId) {
        this(status, uniqueId, null, false, false);
    }

    public CredentialResult(String status, String uniqueId, String username) {
        this(status, uniqueId, username, false, false);
    }

    public CredentialResult(String status, String uniqueId, String username, boolean premium) {
        this(status, uniqueId, username, premium, false);
    }
}
