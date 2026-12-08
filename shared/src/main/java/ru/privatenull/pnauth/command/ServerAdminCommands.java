package ru.privatenull.pnauth.command;

import ru.privatenull.pnauth.config.Config;
import static ru.privatenull.pnauth.command.CommandSupport.normalize;
import static ru.privatenull.pnauth.command.CommandSupport.completed;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.config.ConfigLayout;
import ru.privatenull.pnauth.event.BroadcastRequestedEvent;
import ru.privatenull.pnauth.config.files.LimboFile;
import ru.privatenull.pnauth.limbo.LimboServer;
import ru.privatenull.pnauth.limbo.LimboServers;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.storage.AuthBackupService;
import ru.privatenull.pnauth.storage.AuthMigrationService;

/** Админ-команды о самом сервере: backup, config, limbo, broadcast, migrate. */
final class ServerAdminCommands {
    private final CommandSupport support;
    private final AuthApi api;
    private final AuthMessages messages;
    private final AccountLookup accounts;
    private final AuthMigrationService migration;
    private final ScoutCommand scout;
    private volatile AuthBackupService backups;
    private volatile LimboServer limbo;
    private volatile String limboProvider = "";
    private volatile Executor limboExecutor = Runnable::run;
    private volatile Path configFolder;

    ServerAdminCommands(CommandSupport support, AccountLookup accounts, AuthMigrationService migration) {
        this.support = support;
        this.api = support.api;
        this.messages = support.messages;
        this.accounts = accounts;
        this.migration = migration;
        this.scout = new ScoutCommand(support, migration, () -> backups);
    }

    CompletionStage<List<String>> scout(AuthCommandRequest request, List<String> args) {
        return scout.run(request, args);
    }

    void backups(AuthBackupService value) {
        this.backups = value;
    }

    AuthBackupService backups() {
        return backups;
    }

    void limbo(LimboServer server, String provider, Executor executor) {
        this.limbo = server;
        this.limboProvider = provider;
        this.limboExecutor = executor;
    }

    void configFolder(Path folder) {
        this.configFolder = folder;
    }

    /** /pnauth backup [create [комментарий] | list | info <файл> | restore <файл> [--force]]. */
    CompletionStage<List<String>> backup(List<String> args) {
        AuthBackupService service = backups;
        if (service == null) {
            return completed(Config.TEXTS.ADMIN.ADMIN.BACKUP.DISABLED.text());
        }
        String action = args.isEmpty() ? "create" : normalize(args.get(0));
        switch (action) {
            case "create", "now", "make" -> {
                return service.create(String.join(" ", args.subList(Math.min(1, args.size()), args.size()))).thenApply(backup -> List.of(Config.TEXTS.ADMIN.ADMIN.BACKUP.CREATED.text(Map.of(
                    "file", backup.name(),
                    "accounts", Integer.toString(backup.accounts()),
                    "size", size(backup.size()))))).exceptionally(error -> {
                        support.logFailure("backup", error);
                        return List.of(Config.TEXTS.ADMIN.ADMIN.BACKUP.ERROR.text());
                    });
            }
            case "list" -> {
                return service.list().thenApply(all -> {
                    if (all.isEmpty()) {
                        return List.of(Config.TEXTS.ADMIN.ADMIN.BACKUP.EMPTY.text());
                    }
                    List<String> lines = new ArrayList<>();
                    lines.add(Config.TEXTS.ADMIN.ADMIN.BACKUP.HEADER.text(Map.of(
                        "folder", service.folder().getFileName().toString(), "count", Integer.toString(all.size()))));
                    for (AuthBackupService.Backup backup : all.subList(0, Math.min(10, all.size()))) {
                        lines.add(Config.TEXTS.ADMIN.ADMIN.BACKUP.ENTRY.text(Map.of(
                            "file", backup.name(),
                            "date", messages.formats().date(backup.createdAt()),
                            "size", size(backup.size()))));
                    }
                    return lines;
                });
            }
            case "info" -> {
                if (args.size() != 2) {
                    return completed(Config.TEXTS.ADMIN.ADMIN.COMMANDS.BACKUP.text());
                }
                return service.info(args.get(1)).thenApply(info -> List.of(Config.TEXTS.ADMIN.ADMIN.BACKUP.INFO.text(Map.of(
                    "file", info.name(),
                    "date", messages.formats().date(info.createdAt()),
                    "size", size(info.size()),
                    "accounts", Integer.toString(info.accounts()),
                    "data", Integer.toString(info.addonRows()),
                    "comment", info.comment().isEmpty() ? "-" : info.comment().replace("<", ""))))).exceptionally(error -> {
                        Throwable root = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
                        if (root instanceof IllegalArgumentException) {
                            return List.of(Config.TEXTS.ADMIN.ADMIN.BACKUP.NOT_FOUND.text());
                        }
                        support.logFailure("backup info", error);
                        return List.of(Config.TEXTS.ADMIN.ADMIN.BACKUP.ERROR.text());
                    });
            }
            case "restore" -> {
                boolean force = args.size() == 3 && "--force".equalsIgnoreCase(args.get(2));
                if (args.size() != 2 && !force) {
                    return completed(Config.TEXTS.ADMIN.ADMIN.COMMANDS.BACKUP.text());
                }
                return (force ? service.restoreOver(args.get(1)) : service.restore(args.get(1)))
                    .thenApply(restored -> List.of(Config.TEXTS.ADMIN.ADMIN.BACKUP.RESTORED.text(Map.of(
                    "accounts", Integer.toString(restored.accounts()),
                    "skipped", Integer.toString(restored.skipped()),
                    "data", Integer.toString(restored.addonRows()))))).exceptionally(error -> {
                        Throwable root = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
                        if (root instanceof IllegalArgumentException) {
                            return List.of(Config.TEXTS.ADMIN.ADMIN.BACKUP.NOT_FOUND.text());
                        }
                        support.logFailure("backup restore", error);
                        return List.of(Config.TEXTS.ADMIN.ADMIN.BACKUP.ERROR.text());
                    });
            }
            default -> {
                return completed(Config.TEXTS.ADMIN.ADMIN.COMMANDS.BACKUP.text());
            }
        }
    }

    private static String size(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return (bytes / 1024) + " KB";
        }
        return String.format(Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0);
    }

    /**
     * /pnauth config: все файлы настроек с описаниями. Файл только для Paper показывается, если он есть.
     */
    CompletionStage<List<String>> configFiles() {
        Path folder = configFolder;
        List<String> lines = new ArrayList<>();
        lines.add(Config.TEXTS.ADMIN.ADMIN.FILES.HEADER.text(Map.of("folder", folder != null ? folder.toString() : "")));
        for (ConfigLayout.File file : ConfigLayout.FILES) {
            boolean exists = folder != null && Files.isRegularFile(folder.resolve(file.path()));
            if (file.paperOnly() && !exists) {
                continue;
            }
            lines.add(fileLine(file.path(), file.description(), exists));
        }
        return CompletableFuture.completedFuture(lines);
    }

    private String fileLine(String path, String description, boolean exists) {
        return (exists ? Config.TEXTS.ADMIN.ADMIN.FILES.LINE : Config.TEXTS.ADMIN.ADMIN.FILES.MISSING).text(Map.of("file", path, "description", description));
    }

    CompletionStage<List<String>> limbo(List<String> args) {
        LimboServer server = limbo;
        if (server == null) {
            return completed(Config.TEXTS.ADMIN.ADMIN.LIMBO.OFF.text());
        }
        Map<String, LimboServer> all = server instanceof LimboServers group
            ? group.entries() : Map.of(Config.LIMBO.SERVER_NAME, server);
        if (args.isEmpty()) {
            List<String> lines = new ArrayList<>();
            all.forEach((name, entry) -> {
                LimboFile settings = Config.LIMBO.enabledServers().get(name);
                String line = Config.TEXTS.ADMIN.ADMIN.LIMBO.STATUS.text(Map.of(
                    "type", settings != null ? settings.PROVIDER : limboProvider,
                    "address", entry.host() + ":" + entry.port(),
                    "state", entry.state().name()));
                // Когда серверов несколько, перед строкой статуса — имя на прокси.
                lines.add(all.size() > 1 ? name + ": " + line : line);
            });
            return completed(lines);
        }
        if (args.size() > 2 || !"restart".equalsIgnoreCase(args.get(0))) {
            return completed(Config.TEXTS.ADMIN.ADMIN.COMMANDS.LIMBO.text());
        }
        String only = args.size() == 2 ? args.get(1) : null;
        List<LimboServer> targets = only == null ? List.copyOf(all.values())
            : all.entrySet().stream().filter(entry -> entry.getKey().equalsIgnoreCase(only))
                .map(Map.Entry::getValue).toList();
        if (targets.isEmpty()) {
            return completed(Config.TEXTS.ADMIN.ADMIN.COMMANDS.LIMBO.text());
        }
        // Остановка ждёт процесс, поэтому не в потоке команды.
        limboExecutor.execute(() -> {
            try {
                for (LimboServer target : targets) {
                    target.stop();
                    target.start();
                }
            } catch (RuntimeException error) {
                support.logFailure("limbo-restart", error);
            }
        });
        return completed(Config.TEXTS.ADMIN.ADMIN.LIMBO.RESTARTING.text());
    }

    CompletionStage<List<String>> broadcast(List<String> args) {
        if (args.isEmpty()) {
            return completed(Config.TEXTS.ADMIN.ADMIN.COMMANDS.BROADCAST.text());
        }
        api.events().callEvent(new BroadcastRequestedEvent(String.join(" ", args)));
        return completed(Config.TEXTS.ADMIN.ADMIN.BROADCAST.SUCCESS.text());
    }

    /** /pnauth migrate <источник> <адрес> [логин] [пароль] [--check]: перенос из другого плагина. */
    CompletionStage<List<String>> migrate(List<String> given) {
        boolean check = given.stream().anyMatch("--check"::equalsIgnoreCase);
        List<String> args = given.stream().filter(value -> !"--check".equalsIgnoreCase(value)).toList();
        if (api instanceof AuthService service
            && service.directory() != accounts.local() && accounts.local() != null) {
            // Режим HUB: своя база прокси не используется, перенос в неё ничего не даст.
            support.logFailure("migrate", new IllegalStateException(
                "В режиме HUB переносите аккаунты в базу Hub на отдельном прокси без Hub"));
            return completed(Config.TEXTS.ADMIN.ADMIN.MIGRATE.ERROR.text());
        }
        if (migration == null || args.size() < 2) {
            return completed(Config.TEXTS.ADMIN.ADMIN.COMMANDS.MIGRATE.text());
        }
        try {
            AuthMigrationService.Source source = AuthMigrationService.Source.valueOf(args.get(0).toUpperCase(Locale.ROOT));
            String user = args.size() > 2 ? args.get(2) : "";
            String password = args.size() > 3 ? args.get(3) : "";
            AuthBackupService service = backups;
            // Перед записью — копия базы: перенос можно отменить восстановлением с --force.
            CompletionStage<?> saved = check || service == null ? completed("") : service.create("before migrate " + source);
            return saved.thenCompose(ignored -> migration.migrate(source, args.get(1), user, password, check))
                .thenApply(count -> report(check))
                .exceptionally(error -> {
                    support.logFailure("migrate", error);
                    return List.of(Config.TEXTS.ADMIN.ADMIN.MIGRATE.ERROR.text());
                });
        } catch (IllegalArgumentException exception) {
            return completed(Config.TEXTS.ADMIN.ADMIN.MIGRATE.ERROR.text());
        }
    }

    private List<String> report(boolean check) {
        AuthMigrationService.Report report = migration.lastReport();
        List<String> lines = new ArrayList<>();
        lines.add((check ? Config.TEXTS.ADMIN.ADMIN.MIGRATE.CHECKED : Config.TEXTS.ADMIN.ADMIN.MIGRATE.SUCCESS)
            .text(Map.of("count", Integer.toString(report.imported()))));
        lines.add(Config.TEXTS.ADMIN.ADMIN.MIGRATE.DETAILS.text(Map.of(
            "existing", Integer.toString(report.existing()),
            "nopassword", Integer.toString(report.noPassword().size()),
            "failed", Integer.toString(report.failed().size()))));
        // Списки могут быть длинными: они в консоли.
        if (!report.noPassword().isEmpty() || !report.failed().isEmpty()) {
            support.logFailure("migrate report", new IllegalStateException("Без пароля: "
                + String.join(", ", report.noPassword()) + "; не прочитаны: " + String.join("; ", report.failed())));
        }
        return lines;
    }
}
