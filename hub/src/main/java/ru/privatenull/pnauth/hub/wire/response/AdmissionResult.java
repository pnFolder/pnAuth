package ru.privatenull.pnauth.hub.wire.response;

public record AdmissionResult(boolean allowed, boolean premium, String reason) {
}
