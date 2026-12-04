package ru.privatenull.pnauth.hub.wire.response;

public record AdmissionResult(boolean allowed, boolean premium, String reason, java.util.List<String> accounts,
                              long waitSeconds) {
    public AdmissionResult(boolean allowed, boolean premium, String reason) {
        this(allowed, premium, reason, java.util.List.of(), 0);
    }
}
