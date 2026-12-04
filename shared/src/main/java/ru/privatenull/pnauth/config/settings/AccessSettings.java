package ru.privatenull.pnauth.config.settings;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

public record AccessSettings(boolean blockChat, boolean blockHorizontalMovement, Set<String> unauthenticatedCommands) {
    public AccessSettings {
        unauthenticatedCommands = normalize(unauthenticatedCommands);
    }

    public AccessSettings(boolean blockChat, Set<String> unauthenticatedCommands) {
        this(blockChat, true, unauthenticatedCommands);
    }

    public AccessSettings(boolean blockChat) {
        this(blockChat, true, Set.of());
    }

    public static AccessSettings defaults() {
        return new AccessSettings(
            true,
            true,
            Set.of(
                "auth", "pnauth", "register", "reg", "login", "l", "logout",
                "changepassword", "changepass", "totp", "2fa", "status"
            )
        );
    }

    public static Set<String> normalize(Set<String> commands) {
        if (commands == null) {
            return Set.of();
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String command : commands) {
            if (command != null && !command.isBlank()) {
                String trimmed = command.trim().toLowerCase(Locale.ROOT);
                if (trimmed.startsWith("/")) {
                    trimmed = trimmed.substring(1);
                }
                normalized.add(trimmed);
            }
        }
        return Set.copyOf(normalized);
    }
}
