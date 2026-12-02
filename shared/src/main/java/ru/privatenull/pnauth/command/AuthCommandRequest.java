package ru.privatenull.pnauth.command;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

public record AuthCommandRequest(
    UUID uniqueId,
    String username,
    String command,
    List<String> arguments,
    Predicate<String> permissionChecker
) {
    public AuthCommandRequest {
        command = command != null ? command : "";
        arguments = arguments != null ? List.copyOf(arguments) : List.of();
        permissionChecker = permissionChecker != null ? permissionChecker : permission -> false;
    }

    public AuthCommandRequest(
        UUID uniqueId,
        String username,
        String command,
        List<String> arguments
    ) {
        this(uniqueId, username, command, arguments, permission -> false);
    }

    public boolean isPlayer() {
        return uniqueId != null;
    }

    public boolean hasPermission(String permission) {
        return permissionChecker.test(permission);
    }
}
