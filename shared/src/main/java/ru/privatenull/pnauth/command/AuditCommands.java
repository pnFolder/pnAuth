package ru.privatenull.pnauth.command;

import static ru.privatenull.pnauth.command.CommandSupport.completed;
import static ru.privatenull.pnauth.command.CommandSupport.normalize;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.config.texts.AuditTexts;
import ru.privatenull.pnauth.flow.LoginLog;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.verification.bot.BotLinker;
import ru.privatenull.pnauth.verification.bot.GameLink;

/** /auth history, /auth sessionreset и /auth forcelink: что видит и делает администратор с чужим аккаунтом. */
final class AuditCommands {
    /** Строк на странице у history и ip. */
    static final int PAGE_SIZE = 10;

    private final CommandSupport support;
    private final AuthApi api;
    private final AccountLookup accounts;
    private final LinkCommand links;

    AuditCommands(CommandSupport support, AccountLookup accounts, LinkCommand links) {
        this.support = support;
        this.api = support.api;
        this.accounts = accounts;
        this.links = links;
    }

    CompletionStage<List<String>> history(List<String> args) {
        AuditTexts texts = Config.TEXTS.ADMIN.ADMIN.AUDIT;
        if (args.isEmpty() || args.size() > 2) {
            return completed(texts.HISTORY_USAGE.text());
        }
        int page = page(args.size() == 2 ? args.get(1) : "1");
        return find(args.get(0)).thenCompose(found -> {
            if (found == null) {
                return completed(Config.TEXTS.COMMANDS.PLAYER_NOT_FOUND.text());
            }
            String player = found.realName() != null ? found.realName() : found.username();
            return LoginLog.read(api.addonStorage(LoginLog.NAMESPACE), found.uniqueId()).thenApply(all -> {
                if (all.isEmpty()) {
                    return List.of(texts.HISTORY_EMPTY.text(Map.of("player", player)));
                }
                int pages = pages(all.size());
                int shown = Math.min(page, pages);
                List<String> lines = new ArrayList<>();
                lines.add(texts.HISTORY_HEADER.text(Map.of("player", player, "page", Integer.toString(shown),
                    "pages", Integer.toString(pages), "count", Integer.toString(all.size()))));
                for (LoginLog.Entry entry : slice(all, shown)) {
                    lines.add(texts.HISTORY_ROW.text(Map.of(
                        "time", support.messages.formats().date(Instant.ofEpochMilli(entry.at())),
                        "method", texts.method(entry.method()),
                        "ip", entry.ip().isEmpty() ? "—" : entry.ip())));
                }
                footer(lines, texts, shown, pages, "/pnauth history " + player);
                return lines;
            });
        }).exceptionally(error -> failed("history", error));
    }

    CompletionStage<List<String>> sessionReset(List<String> args) {
        AuditTexts texts = Config.TEXTS.ADMIN.ADMIN.AUDIT;
        if (args.size() != 1) {
            return completed(texts.SESSION_USAGE.text());
        }
        return find(args.get(0)).thenCompose(found -> {
            if (found == null) {
                return completed(Config.TEXTS.COMMANDS.PLAYER_NOT_FOUND.text());
            }
            String player = found.realName() != null ? found.realName() : found.username();
            // Игрок в сети выходит из аккаунта; без сети стираем адрес, по которому его пускали без пароля.
            CompletableFuture<AuthResult> reset = api.isAuthenticated(found.uniqueId())
                ? api.logout(found.uniqueId())
                : CompletableFuture.supplyAsync(() -> {
                    var repository = accounts.local();
                    if (repository != null) {
                        repository.updateLastIp(found.uniqueId(), null);
                    }
                    return AuthResult.SUCCESS;
                }, accounts.executor());
            return reset.thenApply(result -> List.of(result == AuthResult.SUCCESS
                ? texts.SESSION_DONE.text(Map.of("player", player)) : Config.TEXTS.COMMANDS.OPERATION_ERROR.text()));
        }).exceptionally(error -> failed("sessionreset", error));
    }

    CompletionStage<List<String>> forceLink(List<String> args) {
        AuditTexts texts = Config.TEXTS.ADMIN.ADMIN.AUDIT;
        if (args.size() < 3 || args.size() > 4) {
            return completed(texts.FORCELINK_USAGE.text());
        }
        Map<String, GameLink> bots = links.bots();
        GameLink bot = bots.get(LinkCommand.service(normalize(args.get(1))));
        if (bot == null) {
            return completed(texts.FORCELINK_BAD_SERVICE.text(Map.of("list",
                bots.isEmpty() ? "—" : String.join(", ", bots.keySet()))));
        }
        String chat = args.get(2).trim();
        if (chat.isEmpty() || chat.length() > 64) {
            return completed(texts.FORCELINK_BAD_CHAT.text());
        }
        String account = args.size() == 4 ? args.get(3) : chat;
        return find(args.get(0)).thenCompose(found -> {
            if (found == null) {
                return completed(Config.TEXTS.COMMANDS.PLAYER_NOT_FOUND.text());
            }
            String player = found.realName() != null ? found.realName() : found.username();
            return BotLinker.link(bot, found.uniqueId(), chat, account).thenApply(done -> List.of(done
                ? texts.FORCELINK_DONE.text(Map.of("player", player, "service", bot.displayName(), "chat", chat))
                : texts.FORCELINK_REMOTE.text()));
        }).exceptionally(error -> failed("forcelink", error));
    }

    /** Аккаунт по нику; {@code null}, если такого нет. */
    private CompletableFuture<AuthRecord> find(String name) {
        var repo = accounts.directory();
        return repo == null ? CompletableFuture.completedFuture(null) : CompletableFuture.supplyAsync(
            () -> repo.findByUsername(name.toLowerCase(Locale.ROOT)).orElse(null), accounts.executor());
    }

    private List<String> failed(String what, Throwable error) {
        support.logFailure(what, error);
        return List.of(Config.TEXTS.COMMANDS.OPERATION_ERROR.text());
    }

    /** Страница из текста: число от 1, всё остальное — первая. */
    static int page(String text) {
        try {
            return Math.max(1, Integer.parseInt(text.trim()));
        } catch (NumberFormatException notNumber) {
            return 1;
        }
    }

    static int pages(int count) {
        return Math.max(1, (count + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    /** Строки страницы {@code page} (с 1); за последней — последняя. */
    static <T> List<T> slice(List<T> all, int page) {
        int shown = Math.min(Math.max(1, page), pages(all.size()));
        return all.subList((shown - 1) * PAGE_SIZE, Math.min(all.size(), shown * PAGE_SIZE));
    }

    /** Подсказка, как открыть следующую страницу, если она есть. */
    static void footer(List<String> lines, AuditTexts texts, int page, int pages, String command) {
        if (page < pages) {
            lines.add(texts.PAGE_FOOTER.text(Map.of("page", Integer.toString(page), "pages", Integer.toString(pages),
                "command", command, "next", Integer.toString(page + 1))));
        }
    }
}
