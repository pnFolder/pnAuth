package ru.privatenull.pnauth.hub.wire.response;

import java.util.List;

public record AdmissionResult(boolean allowed, boolean premium, String reason, List<String> accounts,
                              long waitSeconds) {
    public AdmissionResult(boolean allowed, boolean premium, String reason) {
        this(allowed, premium, reason, List.of(), 0);
    }
}
