package ru.privatenull.pnauth.config.settings;

import java.util.List;
import java.util.Locale;

/** Как прокси передаёт данные игрока встроенному Limbo. Секреты в {@link #toString()} не попадают. */
public record LimboForwarding(Mode mode, String secret, List<String> tokens) {
    public enum Mode { AUTO, NONE, LEGACY, BUNGEE_GUARD, MODERN }

    public LimboForwarding {
        mode = mode == null ? Mode.AUTO : mode;
        secret = secret == null ? "" : secret.trim();
        tokens = tokens == null ? List.of() : tokens.stream().filter(t -> t != null && !t.isBlank()).toList();
        if (mode == Mode.MODERN && secret.isEmpty()) {
            throw new IllegalArgumentException("forwarding.secret: для MODERN нужен секрет Velocity");
        }
        if (mode == Mode.BUNGEE_GUARD && tokens.isEmpty()) {
            throw new IllegalArgumentException("forwarding.tokens: для BUNGEE_GUARD нужен хотя бы один токен");
        }
    }

    public static LimboForwarding of(String mode, String secret, List<String> tokens) {
        String name = mode == null || mode.isBlank() ? "AUTO" : mode.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        try {
            return new LimboForwarding(Mode.valueOf(name), secret, tokens);
        } catch (IllegalArgumentException error) {
            if (error.getMessage() != null && error.getMessage().startsWith("forwarding.")) {
                throw error;
            }
            throw new IllegalArgumentException(
                "forwarding.mode: нужно AUTO, NONE, LEGACY, BUNGEE_GUARD или MODERN, а не '" + mode + "'");
        }
    }

    public static LimboForwarding auto() {
        return new LimboForwarding(Mode.AUTO, "", List.of());
    }

    @Override
    public String toString() {
        return "LimboForwarding[mode=" + mode + "]";
    }
}
