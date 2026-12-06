package ru.privatenull.pnauth.command;

import java.util.List;
import net.kyori.adventure.audience.Audience;
import org.pnfolder.pnlibrary.api.audience.AudienceExtensions;
import org.pnfolder.pnlibrary.api.audience.Access;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import net.kyori.adventure.util.TriState;

public record AuthCommandRequest(
    UUID uniqueId,
    String username,
    String command,
    List<String> arguments,
    Predicate<String> permissionChecker,
    Function<String, TriState> permissionValues
) {
    public AuthCommandRequest {
        command = command != null ? command : "";
        arguments = arguments != null ? List.copyOf(arguments) : List.of();
        Predicate<String> checker = permissionChecker != null ? permissionChecker : permission -> false;
        permissionChecker = checker;
        permissionValues = permissionValues != null ? permissionValues : node -> checker.test(node) ? TriState.TRUE : TriState.NOT_SET;
    }

    /** Платформа не отличает «запрещено» от «не задано»: значение берётся из да/нет. */
    public AuthCommandRequest(UUID uniqueId, String username, String command, List<String> arguments,
                              Predicate<String> permissionChecker) {
        this(uniqueId, username, command, arguments, permissionChecker, null);
    }

    public AuthCommandRequest(
        UUID uniqueId,
        String username,
        String command,
        List<String> arguments
    ) {
        this(uniqueId, username, command, arguments, permission -> false, null);
    }

    /** Запрос от отправителя: права берутся у него самого, с различием «запрещено» и «не задано». */
    public static AuthCommandRequest from(UUID uniqueId, Audience sender, String command, List<String> arguments) {
        return new AuthCommandRequest(uniqueId, AudienceExtensions.name(sender), command, arguments,
            node -> AudienceExtensions.hasPermission(sender, node), node -> AudienceExtensions.permissionValue(sender, node));
    }

    public boolean isPlayer() {
        return uniqueId != null;
    }

    /** Разрешает ли настройка {@code access} это игроку; {@code permission} — право, зашитое в коде. */
    public boolean allows(Access access, String permission) {
        return access.allows(permissionValues.apply(permission));
    }

    public boolean hasPermission(String permission) {
        return permissionChecker.test(permission);
    }
}
