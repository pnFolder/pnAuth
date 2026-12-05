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
import ru.privatenull.pnauth.config.texts.MessageLayout;
import ru.privatenull.pnauth.event.BroadcastRequestedEvent;
import ru.privatenull.pnauth.limbo.LimboServer;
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

    /** /pnauth backup [list | restore <файл>]. */
    CompletionStage<List<String>> backup(List<String> args) {
        AuthBackupService service = backups;
        if (service == null) {
            return completed(Config.TEXTS.ADMIN.ADMIN.BACKUP.DISABLED.text());
        }
        String action = args.isEmpty() ? "create" : normalize(args.get(0));
        switch (action) {
            case "create", "now", "make" -> {
                return service.create().thenApply(backup -> List.of(Config.TEXTS.ADMIN.ADMIN.BACKUP.CREATED.text(Map.of(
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
            case "restore" -> {
                if (args.size() != 2) {
                    return completed(Config.TEXTS.ADMIN.ADMIN.COMMANDS.BACKUP.text());
                }
                return service.restore(args.get(1)).thenApply(restored -> List.of(Config.TEXTS.ADMIN.ADMIN.BACKUP.RESTORED.text(Map.of(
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
     * /pnauth config: все файлы настроек и текстов с описаниями. Файл только для Paper показывается, если он есть.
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
        lines.add(Config.TEXTS.ADMIN.ADMIN.FILES.TEXTS.text());
        List<MessageLayout.TextFile> texts = new ArrayList<>(
            MessageLayout.FILES);
        texts.addAll(MessageLayout.BOT_FILES);
        for (MessageLayout.TextFile file : texts) {
            boolean exists = folder != null && Files.isRegularFile(folder.resolve(file.path()));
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
        if (args.isEmpty()) {
            return completed(Config.TEXTS.ADMIN.ADMIN.LIMBO.STATUS.text(Map.of(
                "type", limboProvider,
                "address", server.host() + ":" + server.port(),
                "state", server.state().name())));
        }
        if (args.size() != 1 || !"restart".equalsIgnoreCase(args.get(0))) {
            return completed(Config.TEXTS.ADMIN.ADMIN.COMMANDS.LIMBO.text());
        }
        // Остановка ждёт процесс, поэтому не в потоке команды.
        limboExecutor.execute(() -> {
            try {
                server.stop();
                server.start();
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

    /** /pnauth migrate <источник> <адрес> [логин] [пароль]: перенос из другого плагина. */
    CompletionStage<List<String>> migrate(List<String> args) {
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
            return migration.migrate(source, args.get(1), user, password)
                .thenApply(count -> List.of(Config.TEXTS.ADMIN.ADMIN.MIGRATE.SUCCESS.text(Map.of("count", count.toString()))))
                .exceptionally(error -> {
                    support.logFailure("migrate", error);
                    return List.of(Config.TEXTS.ADMIN.ADMIN.MIGRATE.ERROR.text());
                });
        } catch (IllegalArgumentException exception) {
            return completed(Config.TEXTS.ADMIN.ADMIN.MIGRATE.ERROR.text());
        }
    }
}
