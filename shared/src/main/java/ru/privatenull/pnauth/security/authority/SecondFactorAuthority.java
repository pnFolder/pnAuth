package ru.privatenull.pnauth.security.authority;

import ru.privatenull.pnauth.api.TotpSetup;

import java.util.UUID;
import java.util.concurrent.CompletionStage;

public interface SecondFactorAuthority {
    CompletionStage<TotpSetup> beginSetup(UUID uniqueId, String password, String issuer);

    CompletionStage<CredentialDecision> confirmSetup(UUID uniqueId, String code);

    CompletionStage<CredentialDecision> verify(UUID uniqueId, String code);

    CompletionStage<CredentialDecision> disable(UUID uniqueId, String password, String code);
}
