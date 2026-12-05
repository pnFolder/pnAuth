package ru.privatenull.pnauth.command;

import java.util.List;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.config.files.CommandsFile;

/** Ярлыки на чужие команды: {@code survival: server survival}. Работают только у вошедших игроков. */
final class ExternalShortcuts {
    private ExternalShortcuts() {
    }

    static String root(String target) {
        return target.trim().split(" +")[0];
    }

    /** Ярлык ведёт не на команду pnAuth и не по кругу на другой ярлык. */
    static boolean allowed(CommandsFile settings, String shortcut) {
        String target = settings.shortcuts().get(shortcut);
        if (target == null || settings.canonical(shortcut).isPresent()) {
            return false;
        }
        String root = CommandsFile.clean(root(target));
        return !root.equals(shortcut) && !settings.shortcuts().containsKey(root) && settings.canonical(root).isEmpty();
    }

    static List<String> run(String target, AuthCommandRequest request, AuthApi api, AuthPlatformBridge platform) {
        // Иначе ярлык обошёл бы запрет команд до входа.
        if (!request.isPlayer() || !api.isAuthenticated(request.uniqueId())) {
            return List.of(Config.TEXTS.COMMANDS.RESULT.NOT_AUTHENTICATED.text());
        }
        String line = request.arguments().isEmpty() ? target : target + " " + String.join(" ", request.arguments());
        return platform.runAsPlayer(request.uniqueId(), line) ? List.of() : List.of(Config.TEXTS.COMMANDS.OPERATION_ERROR.text());
    }
}
