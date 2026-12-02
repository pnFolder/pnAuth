package ru.privatenull.pnauth.service.core;

import ru.privatenull.pnauth.api.TotpSetup;

/** Начатая, но ещё не подтверждённая настройка TOTP. */
public record PendingTotpSetup(long generation, TotpSetup setup, long expiresAt) {
}
