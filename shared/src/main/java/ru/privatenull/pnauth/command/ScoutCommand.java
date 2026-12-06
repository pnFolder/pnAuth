package ru.privatenull.pnauth.command;

import static ru.privatenull.pnauth.command.CommandSupport.completed;

import java.sql.SQLException;
import ru.privatenull.pnauth.scout.ScoutAddress;
import ru.privatenull.pnauth.message.Message;
import java.util.Set;
import java.util.Locale;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.scout.Scout;
import ru.privatenull.pnauth.scout.ScoutRole;
import ru.privatenull.pnauth.storage.AuthBackupService;
import ru.privatenull.pnauth.storage.AuthMigrationService;

/**
 * /auth scout: Следопыт. Подключение и проверка паролем — только из консоли: в этих командах есть пароли, а
 * команды игроков пишутся в журналы прокси. Остальное можно и из игры, кнопками.
 */
final class ScoutCommand {
    private final CommandSupport support;
    private final AuthMigrationService migration;
    private final Supplier<AuthBackupService> backups;
    private volatile Scout scout;

    ScoutCommand(CommandSupport support, AuthMigrationService migration, Supplier<AuthBackupService> backups) {
        this.support = support;
        this.migration = migration;
        this.backups = backups;
    }

    private static final Set<String> ACTIONS = Set.of("help", "show", "table", "set", "ok", "why", "test", "import");

    CompletionStage<List<String>> run(AuthCommandRequest request, List<String> args) {
        String action = args.isEmpty() ? "help" : args.get(0).toLowerCase(Locale.ROOT);
        if ("help".equals(action) || migration == null) {
            return completed(help());
        }
        boolean connect = !ACTIONS.contains(action);
        if (request.isPlayer() && (connect || "test".equals(action))) {
            return completed(Config.TEXTS.ADMIN.ADMIN.SCOUT.CONSOLE_ONLY.text());
        }
        if (connect) {
            return later(() -> connect(args));
        }
        Scout current = scout;
        if (current == null) {
            return completed(Config.TEXTS.ADMIN.ADMIN.SCOUT.NOTHING_YET.text());
        }
        return switch (action) {
            case "show" -> completed(report(current));
            case "table" -> later(() -> {
                current.table(args.get(1));
                return report(current);
            });
            case "set" -> later(() -> {
                current.set(ScoutRole.parse(args.get(1)), args.get(2));
                return report(current);
            });
            case "ok" -> later(() -> {
                // Подтверждение всех сомнительных полей разом: они становятся указанными вручную.
                current.fields().entrySet().stream().filter(entry -> entry.getValue().needsConfirm())
                    .map(entry -> Map.entry(entry.getKey(), entry.getValue().column())).toList()
                    .forEach(entry -> current.set(entry.getKey(), entry.getValue()));
                return report(current);
            });
            case "why" -> later(() -> {
                Scout.Field field = current.fields().get(ScoutRole.parse(args.get(1)));
                return List.of(Config.TEXTS.ADMIN.ADMIN.SCOUT.WHY.text(Map.of(
                    "role", args.get(1), "why", field == null ? "-" : field.why())));
            });
            case "test" -> later(() -> List.of(args.size() == 3 && current.test(args.get(1), args.get(2))
                ? Config.TEXTS.ADMIN.ADMIN.SCOUT.TEST_OK.text(Map.of("recipe", current.recipe().name()))
                : Config.TEXTS.ADMIN.ADMIN.SCOUT.TEST_FAILED.text()));
            case "import" -> transfer(current, args.stream().anyMatch("--check"::equalsIgnoreCase));
            default -> completed(help());
        };
    }

    private CompletionStage<List<String>> transfer(Scout current, boolean check) {
        if (!current.ready()) {
            return completed(Config.TEXTS.ADMIN.ADMIN.SCOUT.NOT_READY.text());
        }
        AuthBackupService service = backups.get();
        CompletionStage<?> saved = check || service == null ? completed("") : service.create("before scout import");
        return saved.thenCompose(ignored -> current.transfer(migration, check))
            .thenApply(count -> {
                AuthMigrationService.Report report = migration.lastReport();
                if (!report.noPassword().isEmpty() || !report.failed().isEmpty()) {
                    support.logFailure("scout report", new IllegalStateException("Без пароля: "
                        + String.join(", ", report.noPassword()) + "; не прочитаны: " + String.join("; ", report.failed())));
                }
                return List.of((check ? Config.TEXTS.ADMIN.ADMIN.MIGRATE.CHECKED : Config.TEXTS.ADMIN.ADMIN.MIGRATE.SUCCESS)
                        .text(Map.of("count", count.toString())),
                    Config.TEXTS.ADMIN.ADMIN.MIGRATE.DETAILS.text(Map.of(
                        "existing", Integer.toString(report.existing()),
                        "nopassword", Integer.toString(report.noPassword().size()),
                        "failed", Integer.toString(report.failed().size()))));
            })
            .exceptionally(error -> {
                support.logFailure("scout import", error);
                return List.of(Config.TEXTS.ADMIN.ADMIN.MIGRATE.ERROR.text());
            });
    }

    private static List<String> help() {
        return List.of(Config.TEXTS.ADMIN.ADMIN.SCOUT.HELP.text());
    }

    /** Путь может содержать пробелы: тогда он весь — одно целое. */
    private List<String> connect(List<String> args) throws SQLException {
        String whole = String.join(" ", args);
        boolean isPath = !whole.contains("://") && !whole.startsWith("jdbc:") && Files.exists(Path.of(whole));
        ScoutAddress address = isPath ? ScoutAddress.resolve(whole, "", "")
            : ScoutAddress.resolve(args.get(0), args.size() > 1 ? args.get(1) : "", args.size() > 2 ? args.get(2) : "");
        scout = Scout.look(address);
        return report(scout);
    }

    private static List<String> report(Scout scout) {
        List<String> lines = new ArrayList<>();
        lines.add(Config.TEXTS.ADMIN.ADMIN.SCOUT.TABLE.text(Map.of(
            "table", scout.tableName().isEmpty() ? "-" : safe(scout.tableName()),
            "columns", safe(String.join(", ", scout.columns())))));
        for (ScoutRole role : ScoutRole.values()) {
            Scout.Field field = scout.fields().get(role);
            lines.add(field == null
                ? Config.TEXTS.ADMIN.ADMIN.SCOUT.MISSING.text(Map.of("role", role.key()))
                : (field.needsConfirm() ? Config.TEXTS.ADMIN.ADMIN.SCOUT.DOUBT : Config.TEXTS.ADMIN.ADMIN.SCOUT.FIELD).text(Map.of(
                    "role", role.key(), "column", safe(field.column()), "percent", Integer.toString(field.confidence()))));
        }
        // Имена из чужой базы попадают в кнопку, только если в них нечему сломать разметку или команду.
        scout.tableNames().stream().filter(name -> name.matches("[A-Za-z0-9_]+") && !name.equals(scout.tableName())).limit(10)
            .forEach(name -> lines.add(Config.TEXTS.ADMIN.ADMIN.SCOUT.PICK.text(Map.of("table", name))));
        lines.add(Config.TEXTS.ADMIN.ADMIN.SCOUT.ACTIONS.text());
        return lines;
    }

    /** Чужое название не должно стать разметкой сообщения. */
    private static String safe(String value) {
        return value.replaceAll("[<>'\\\\\"]", "");
    }

    private interface Work {
        List<String> run() throws SQLException;
    }

    /** Чужая база может отвечать долго: не в потоке команд. Адрес и пароли в сообщения не попадают. */
    private CompletionStage<List<String>> later(Work work) {
        Executor pool = java.util.concurrent.ForkJoinPool.commonPool();
        return CompletableFuture.supplyAsync(() -> {
            try {
                return work.run();
            } catch (ScoutAddress.Refused refused) {
                return List.of(problem(refused.problem(), String.valueOf(refused.getMessage())));
            } catch (SQLException error) {
                support.logFailure("scout", new IllegalStateException(error.getClass().getSimpleName() + " " + error.getSQLState()));
                return List.of(problem(ScoutAddress.explain(error), String.valueOf(error.getSQLState())));
            } catch (RuntimeException error) {
                support.logFailure("scout", new IllegalStateException(error.getClass().getSimpleName()));
                String reason = error instanceof IllegalStateException || error instanceof IllegalArgumentException
                    ? String.valueOf(error.getMessage()) : error.getClass().getSimpleName();
                return List.of(Config.TEXTS.ADMIN.ADMIN.SCOUT.ERROR.text(Map.of("reason", reason.replace("<", ""))));
            }
        }, pool);
    }

    private static String problem(ScoutAddress.Problem problem, String detail) {
        var texts = Config.TEXTS.ADMIN.ADMIN.SCOUT;
        Message message = switch (problem) {
            case NO_FILE -> texts.NO_FILE;
            case NO_DATABASE_IN_FOLDER -> texts.NO_DATABASE_IN_FOLDER;
            case SEVERAL_DATABASES -> texts.SEVERAL_DATABASES;
            case NOT_RECOGNIZED -> texts.NOT_RECOGNIZED;
            case WRONG_PASSWORD -> texts.WRONG_PASSWORD;
            case UNREACHABLE -> texts.UNREACHABLE;
            case UNKNOWN_DATABASE -> texts.UNKNOWN_DATABASE;
            case NO_DRIVER -> texts.NO_DRIVER;
            case OTHER -> texts.ERROR;
        };
        return message.text(Map.of("reason", safe(detail)));
    }
}
