package ru.privatenull.pnauth.command;

import ru.privatenull.pnauth.message.Figures;
import static ru.privatenull.pnauth.command.CommandSupport.normalize;
import java.util.concurrent.TimeUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import ru.privatenull.pnauth.storage.AuthMigrationService;
import ru.privatenull.pnauth.storage.AuthBackupService;

/** Подсказки по Tab. */
final class CommandSuggestions {
    private static final List<String> ADMIN_SUBCOMMANDS = List.of(
        "info", "ip", "alerts", "security", "figures", "bar", "unlink", "unlock", "freeze", "unfreeze", "limbo", "config",
        "backup", "reload", "unregister", "changepassword", "forcelogin", "forceregister", "forcepremium", "broadcast", "migrate", "scout", "presence", "release",
        "history", "sessionreset", "forcelink", "session", "notices", "downloads");

    private final LinkCommand links;
    private final ServerAdminCommands server;

    CommandSuggestions(LinkCommand links, ServerAdminCommands server) {
        this.links = links;
        this.server = server;
    }

    /** {@code migrate <плагин> <адрес> [логин] [пароль] [--check]}. */
    private static List<String> migrateOptions(List<String> arguments) {
        String prefix = normalize(arguments.get(arguments.size() - 1));
        List<String> options = switch (arguments.size()) {
            case 2 -> Arrays.stream(AuthMigrationService.Source.values())
                .map(source -> source.name().toLowerCase(Locale.ROOT)).toList();
            case 3 -> List.of("jdbc:h2:file:", "jdbc:sqlite:", "jdbc:mysql://", "jdbc:mariadb://", "jdbc:postgresql://");
            default -> List.of("--check");
        };
        return options.stream().filter(option -> option.startsWith(prefix)).toList();
    }

    List<String> suggest(String command, List<String> arguments) {
        String normalized = normalize(command);
        if (("auth".equals(normalized) || "pnauth".equals(normalized)) && arguments.isEmpty()) {
            return ADMIN_SUBCOMMANDS;
        }
        if ("link".equals(normalized) && arguments.size() <= 2) {
            String prefix = arguments.isEmpty() ? "" : normalize(arguments.get(arguments.size() - 1));
            List<String> options = new ArrayList<>();
            if (arguments.size() <= 1) {
                options.addAll(links.bots().keySet());
                options.add("accept");
                options.add("deny");
                options.add("remove");
            } else if ("remove".equals(normalize(arguments.get(0))) || "unlink".equals(normalize(arguments.get(0)))) {
                options.addAll(links.bots().keySet());
            }
            return options.stream().filter(entry -> entry.startsWith(prefix)).toList();
        }
        if (("auth".equals(normalized) || "pnauth".equals(normalized)) && arguments.size() == 3
            && "forcelink".equals(normalize(arguments.get(0)))) {
            String prefix = normalize(arguments.get(2));
            return links.bots().keySet().stream().filter(id -> id.startsWith(prefix)).toList();
        }
        if (("auth".equals(normalized) || "pnauth".equals(normalized)) && arguments.size() == 2
            && "figures".equals(normalize(arguments.get(0)))) {
            String prefix = normalize(arguments.get(1));
            return Figures.all().stream().map(Figures.Figure::id).filter(id -> id.startsWith(prefix)).toList();
        }
        if (("auth".equals(normalized) || "pnauth".equals(normalized)) && arguments.size() == 2
            && "backup".equals(normalize(arguments.get(0)))) {
            String prefix = normalize(arguments.get(1));
            return List.of("create", "list", "info", "restore").stream().filter(entry -> entry.startsWith(prefix)).toList();
        }
        if (("auth".equals(normalized) || "pnauth".equals(normalized)) && arguments.size() == 3
            && "backup".equals(normalize(arguments.get(0))) && List.of("info", "restore").contains(normalize(arguments.get(1)))) {
            AuthBackupService service = server.backups();
            if (service == null) {
                return List.of();
            }
            String prefix = arguments.get(2);
            try {
                // С пределом: на главном потоке Paper задача не начнётся, пока мы ждём.
                return service.list().completeOnTimeout(List.of(), 200, TimeUnit.MILLISECONDS).join().stream().map(AuthBackupService.Backup::name)
                    .filter(name -> name.startsWith(prefix)).limit(20).toList();
            } catch (RuntimeException failure) {
                return List.of();
            }
        }
        if (("auth".equals(normalized) || "pnauth".equals(normalized)) && arguments.size() >= 2
            && "migrate".equals(normalize(arguments.get(0)))) {
            return migrateOptions(arguments);
        }
        if ("auth".equals(normalized) || "pnauth".equals(normalized)) {
            String prefix = arguments.isEmpty() ? "" : normalize(arguments.get(arguments.size() - 1));
            return ADMIN_SUBCOMMANDS.stream()
                .filter(entry -> entry.startsWith(prefix))
                .toList();
        }
        return List.of();
    }
}
