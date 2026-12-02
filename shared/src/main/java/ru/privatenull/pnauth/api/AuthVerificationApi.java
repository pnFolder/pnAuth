package ru.privatenull.pnauth.api;

import ru.privatenull.pnauth.verification.VerificationService;

/** Exposes the structured {@link VerificationService} for 2FA and external verification providers. */
public interface AuthVerificationApi {
    /** Returns the active verification service. */
    VerificationService verification();
}
