package ru.privatenull.pnauth.api;

import java.util.List;

/**
 * Initial TOTP two-factor setup payload returned when beginning 2FA enrollment.
 *
 * @param secret Base32-encoded TOTP secret key
 * @param provisioningUri {@code otpauth://} URI suitable for QR code generation
 * @param recoveryCodes one-time backup recovery codes generated for the account
 */
public record TotpSetup(String secret, String provisioningUri, List<String> recoveryCodes) {
}
