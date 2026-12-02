package ru.privatenull.pnauth.hub.wire;

public record AdmissionResult(boolean allowed, boolean premium, String reason) {
}
