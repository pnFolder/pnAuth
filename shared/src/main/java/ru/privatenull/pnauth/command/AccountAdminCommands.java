package ru.privatenull.pnauth.command;

import ru.privatenull.pnauth.config.Config;
import static ru.privatenull.pnauth.command.CommandSupport.blank;
import static ru.privatenull.pnauth.command.CommandSupport.normalize;
import static ru.privatenull.pnauth.command.CommandSupport.completed;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.stream.Collectors;
import ru.privatenull.pnauth.api.AccessBlocks;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.flow.MultiAccountAlerts;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.security.AccountProtection;
import ru.privatenull.pnauth.security.CaptchaGuard;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.verification.bot.ChatBot;
import ru.privatenull.pnauth.verification.bot.GameLink;
import ru.privatenull.pnauth.message.Message;

/** Админ-команды об аккаунтах: info, ip, unlink, unlock, freeze, alerts. */
final class AccountAdminCommands {
    private final CommandSupport support;
    private final AuthApi api;
    private final AuthMessages messages;
    private final AccountLookup accounts;
    private final LinkCommand linkCommand;
    private volatile AccountProtection protection;
    private volatile CaptchaGuard captchaGuard;

    AccountAdminCommands(CommandSupport support, AccountLookup accounts, LinkCommand links) {
        this.support = support;
        this.api = support.api;
        this.messages = support.messages;
        this.accounts = accounts;
        this.linkCommand = links;
    }

    void protection(AccountProtection value) {
        this.protection = value;
    }

    void captchaGuard(CaptchaGuard guard) {
        this.captchaGuard = guard;
    }

    /** /pnauth unlink <ник> — что привязано; /pnauth unlink <ник> <мессенджер|all> — отвязать, где бы это ни было запрещено. */
    CompletionStage<List<String>> adminUnlink(List<String> args) {
        var repo = accounts.directory();
        if (repo == null || linkCommand.bots().isEmpty()) {
            return completed(Config.TEXTS.MESSENGERS.LINK.DISABLED.text());
        }
        if (args.isEmpty() || args.size() > 2) {
            return completed(Config.TEXTS.ADMIN.ADMIN.COMMANDS.UNLINK.text());
        }
        String name = args.get(0);
        String wanted = args.size() == 2 ? LinkCommand.service(normalize(args.get(1))) : null;
        return CompletableFuture
            .supplyAsync(() -> repo.findByUsername(name.toLowerCase(Locale.ROOT)), accounts.executor())
            .thenCompose(found -> {
                if (found.isEmpty()) {
                    return CompletableFuture.completedFuture(List.of(Config.TEXTS.COMMANDS.PLAYER_NOT_FOUND.text()));
                }
                UUID playerId = found.get().uniqueId();
                String player = found.get().realName();
                return api.verification().bindings(playerId).thenCompose(bindings -> {
                    List<GameLink> linked = linkCommand.bots().values().stream()
                        .filter(bot -> bindings.stream().anyMatch(binding -> bot.id().equals(binding.providerId())))
                        .filter(bot -> wanted == null || "all".equals(wanted) || bot.id().equals(wanted))
                        .toList();
                    if (linked.isEmpty()) {
                        return CompletableFuture.completedFuture(
                            List.of(Config.TEXTS.ADMIN.ADMIN.UNLINK.NOTHING.text(Map.of("player", player))));
                    }
                    if (wanted == null) {
                        return CompletableFuture.completedFuture(linked.stream().map(bot -> Config.TEXTS.ADMIN.ADMIN.UNLINK.ENTRY.text(Map.of("player", player, "service", bot.displayName(), "id", bot.id(),
                                "account", bindings.stream().filter(binding -> bot.id().equals(binding.providerId()))
                                    .map(binding -> binding.metadata().getOrDefault(ChatBot.ACCOUNT, "—"))
                                    .findFirst().orElse("—")))).toList());
                    }
                    CompletableFuture<?>[] removals = linked.stream().map(bot -> bot.unlink(playerId))
                        .toArray(CompletableFuture[]::new);
                    return CompletableFuture.allOf(removals).thenApply(done -> linked.stream().map(bot -> Config.TEXTS.ADMIN.ADMIN.UNLINK.DONE.text(Map.of("player", player, "service", bot.displayName()))).toList());
                });
            });
    }

    CompletionStage<List<String>> info(String name) {
        var repo = accounts.directory();
        if (repo == null) {
            return completed(Config.TEXTS.ADMIN.ADMIN.BACKUP.DISABLED.text());
        }
        return CompletableFuture.supplyAsync(() -> {
            Optional<AuthRecord> found = repo.findByUsername(name.toLowerCase(Locale.ROOT));
            int sameIp = found.map(record -> {
                String ip = blank(record.lastIp()) ? record.registeredIp() : record.lastIp();
                return blank(ip) ? 0 : repo.findByIp(ip).size();
            }).orElse(0);
            return Map.entry(found, sameIp);
        }, accounts.executor()).thenCompose(entry -> {
            if (entry.getKey().isEmpty()) {
                return CompletableFuture.completedFuture(List.of(Config.TEXTS.COMMANDS.PLAYER_NOT_FOUND.text()));
            }
            AuthRecord record = entry.getKey().get();
            String accountName = record.realName() != null ? record.realName() : record.username();
            return api.verification().bindings(record.uniqueId()).thenCombine(api.blocks(accountName), (bindings, blocks) -> {
                AuthStatus status = api.status(record.uniqueId());
                String state = switch (status) {
                    case AUTHENTICATED -> Config.TEXTS.ADMIN.ADMIN.INFO.STATE_AUTHENTICATED.text();
                    case UNAUTHENTICATED, TOTP_PENDING, UNREGISTERED -> Config.TEXTS.ADMIN.ADMIN.INFO.STATE_WAITING.text();
                    default -> Config.TEXTS.ADMIN.ADMIN.INFO.STATE_OFFLINE.text();
                };
                String links = bindings.isEmpty() ? Config.TEXTS.ADMIN.ADMIN.INFO.NONE.text() : bindings.stream()
                    .map(binding -> {
                        GameLink bot = linkCommand.bots().get(binding.providerId());
                        String service = bot != null ? bot.displayName() : binding.providerId();
                        String account = binding.metadata().get(ChatBot.ACCOUNT);
                        return account == null || account.isBlank() ? service : service + " " + account;
                    })
                    .collect(Collectors.joining(", "));
                String lastIp = blank(record.lastIp()) ? "—" : record.lastIp();
                Map<String, String> values = new HashMap<>();
                values.put("player", record.realName() != null ? record.realName() : record.username());
                values.put("state", state);
                values.put("uuid", record.uniqueId().toString());
                values.put("registered_at", date(record.registeredAt()));
                values.put("registered_ip", blank(record.registeredIp()) ? "—" : record.registeredIp());
                values.put("last_login", record.lastLoginAt() != null
                    ? date(record.lastLoginAt())
                    : Config.TEXTS.ADMIN.ADMIN.INFO.NEVER.text());
                values.put("last_ip", lastIp);
                values.put("totp", (record.totpSecret() != null ? Config.TEXTS.ADMIN.ADMIN.INFO.ON : Config.TEXTS.ADMIN.ADMIN.INFO.OFF).text());
                values.put("premium", (record.premium() ? Config.TEXTS.ADMIN.ADMIN.INFO.YES : Config.TEXTS.ADMIN.ADMIN.INFO.NO).text());
                values.put("links", links);
                values.put("count", Integer.toString(entry.getValue()));
                List<String> lines = new ArrayList<>();
                for (Message line : List.of(Config.TEXTS.ADMIN.ADMIN.INFO.HEADER, Config.TEXTS.ADMIN.ADMIN.INFO.UUID, Config.TEXTS.ADMIN.ADMIN.INFO.REGISTERED,
                    Config.TEXTS.ADMIN.ADMIN.INFO.LAST_LOGIN, Config.TEXTS.ADMIN.ADMIN.INFO.PROTECTION, Config.TEXTS.ADMIN.ADMIN.INFO.LINKS)) {
                    lines.add(messages.text(line, values));
                }
                if (entry.getValue() > 1) {
                    lines.add(Config.TEXTS.ADMIN.ADMIN.INFO.SAME_IP.text(values));
                }
                if (blocks.any()) {
                    values.put("blocks", blocksText(blocks));
                    lines.add(Config.TEXTS.ADMIN.ADMIN.INFO.BLOCKS.text(values));
                }
                lines.add(Config.TEXTS.ADMIN.ADMIN.INFO.ACTIONS.text(values));
                return lines;
            });
        }).exceptionally(error -> {
            support.logFailure("info", error);
            return List.of(Config.TEXTS.COMMANDS.OPERATION_ERROR.text());
        });
    }

    /** /pnauth ip <IP | игрок>: все аккаунты, которые регистрировались или входили с этого IP. */
    CompletionStage<List<String>> ip(String target, int page) {
        var repo = accounts.directory();
        if (repo == null) {
            return completed(Config.TEXTS.ADMIN.ADMIN.BACKUP.DISABLED.text());
        }
        return CompletableFuture.supplyAsync(() -> {
            String ip = target;
            if (!target.contains(".") && !target.contains(":")) {
                Optional<AuthRecord> player = repo.findByUsername(target.toLowerCase(Locale.ROOT));
                if (player.isEmpty()) {
                    return List.of(Config.TEXTS.COMMANDS.PLAYER_NOT_FOUND.text());
                }
                ip = blank(player.get().lastIp()) ? player.get().registeredIp() : player.get().lastIp();
                if (blank(ip)) {
                    return List.of(Config.TEXTS.ADMIN.ADMIN.IP.EMPTY.text(Map.of("ip", "—")));
                }
            }
            List<AuthRecord> accounts = repo.findByIp(ip);
            if (accounts.isEmpty()) {
                return List.of(Config.TEXTS.ADMIN.ADMIN.IP.EMPTY.text(Map.of("ip", ip)));
            }
            List<String> lines = new ArrayList<>();
            lines.add(Config.TEXTS.ADMIN.ADMIN.IP.HEADER.text(Map.of("ip", ip, "count", Integer.toString(accounts.size()))));
            int pages = AuditCommands.pages(accounts.size());
            for (AuthRecord record : AuditCommands.slice(accounts, page)) {
                boolean registered = ip.equals(record.registeredIp());
                boolean logged = ip.equals(record.lastIp());
                Message where = registered && logged ? Config.TEXTS.ADMIN.ADMIN.IP.BOTH
                    : registered ? Config.TEXTS.ADMIN.ADMIN.IP.REGISTERED_HERE : Config.TEXTS.ADMIN.ADMIN.IP.LOGGED_HERE;
                String how = where.text();
                lines.add(Config.TEXTS.ADMIN.ADMIN.IP.ENTRY.text(Map.of(
                    "player", record.realName() != null ? record.realName() : record.username(),
                    "how", how,
                    "last_login", record.lastLoginAt() != null
                        ? date(record.lastLoginAt())
                        : Config.TEXTS.ADMIN.ADMIN.INFO.NEVER.text())));
            }
            AuditCommands.footer(lines, Config.TEXTS.ADMIN.ADMIN.AUDIT, Math.min(page, pages), pages, "/pnauth ip " + ip);
            return lines;
        }, accounts.executor()).exceptionally(error -> {
            support.logFailure("ip", error);
            return List.of(Config.TEXTS.COMMANDS.OPERATION_ERROR.text());
        });
    }

    /** Блокировки одной строкой: «перезаход 4 с, вход 50 с, IP 30 с». */
    private String blocksText(AccessBlocks blocks) {
        List<String> parts = new ArrayList<>();
        if (blocks.rejoinSeconds() > 0) {
            parts.add(Config.TEXTS.ADMIN.ADMIN.UNLOCK.REJOIN.text(Map.of("seconds", Long.toString(blocks.rejoinSeconds()))));
        }
        if (blocks.lockoutSeconds() > 0) {
            parts.add(Config.TEXTS.ADMIN.ADMIN.UNLOCK.LOCKOUT.text(Map.of("seconds", Long.toString(blocks.lockoutSeconds()))));
        }
        if (blocks.banSeconds() > 0) {
            parts.add(Config.TEXTS.ADMIN.ADMIN.UNLOCK.BAN.text(Map.of("seconds", Long.toString(blocks.banSeconds()))));
        }
        return String.join(", ", parts);
    }

    /** /pnauth alerts: включить или выключить себе уведомления о мультиаккаунтах. */
    CompletionStage<List<String>> alerts(AuthCommandRequest request) {
        if (!request.isPlayer()) {
            return completed(Config.TEXTS.COMMANDS.ONLY_PLAYER.text());
        }
        var repo = accounts.directory();
        if (repo == null) {
            return completed(Config.TEXTS.ADMIN.ADMIN.BACKUP.DISABLED.text());
        }
        return CompletableFuture.supplyAsync(() -> {
            boolean on = MultiAccountAlerts.toggle(repo, request.uniqueId(), System.currentTimeMillis());
            return List.of((on ? Config.TEXTS.ADMIN.ADMIN.ALTS.ON : Config.TEXTS.ADMIN.ADMIN.ALTS.OFF).text());
        }, accounts.executor()).exceptionally(error -> {
            support.logFailure("alerts", error);
            return List.of(Config.TEXTS.COMMANDS.OPERATION_ERROR.text());
        });
    }

    /** /pnauth freeze | unfreeze <игрок>. */
    CompletionStage<List<String>> freeze(String command, List<String> args) {
        AccountProtection guard = protection;
        if (guard == null || args.size() != 1) {
            return completed(Config.TEXTS.ADMIN.ADMIN.FREEZE.USAGE.text());
        }
        String target = args.get(0);
        return CompletableFuture.supplyAsync(() -> {
            UUID id = accounts.accountId(target).orElse(null);
            if (id == null) {
                return List.of(Config.TEXTS.COMMANDS.PLAYER_NOT_FOUND.text());
            }
            Map<String, String> values = Map.of("target", target);
            if ("unfreeze".equals(command)) {
                return List.of((guard.unfreeze(id) ? Config.TEXTS.ADMIN.ADMIN.FREEZE.UNFROZEN : Config.TEXTS.ADMIN.ADMIN.FREEZE.NOT_FROZEN).text(values));
            }
            guard.freeze(id);
            AuthEnvironment platform = api.platform();
            var proxy = platform == null ? null : platform.getProxy();
            var player = proxy == null ? null : proxy.player(id);
            if (player != null) {
                player.disconnect(MessageComponents.deserialize(
                    Config.TEXTS.LOGIN.KICK.FROZEN.text(Map.of("service", "pnAuth")), messages.format()));
            }
            return List.of(Config.TEXTS.ADMIN.ADMIN.FREEZE.FROZEN.text(values));
        }, accounts.executor()).exceptionally(error -> {
            support.logFailure(command, error);
            return List.of(Config.TEXTS.COMMANDS.OPERATION_ERROR.text());
        });
    }

    /** /pnauth unlock [ник | IP]: без цели — список блокировок за капчу. */
    CompletionStage<List<String>> unlock(List<String> args) {
        CaptchaGuard guard = captchaGuard;
        if (args.size() != 1) {
            List<String> lines = new ArrayList<>();
            lines.add(Config.TEXTS.ADMIN.ADMIN.COMMANDS.UNLOCK.text());
            if (guard != null) {
                guard.blocked().forEach(block -> lines.add(Config.TEXTS.ADMIN.ADMIN.UNLOCK.CAPTCHA_ENTRY.text(Map.of(
                    "player", block.name().isEmpty() ? block.ip() : block.name(),
                    "ip", block.ip(),
                    "seconds", Long.toString(block.seconds())))));
            }
            return CompletableFuture.completedFuture(lines);
        }
        String target = args.get(0);
        boolean captchaLifted = guard != null && guard.reset(target);
        return api.unlock(target).thenApply(lifted -> {
            if (!lifted.any() && !captchaLifted) {
                return List.of(Config.TEXTS.ADMIN.ADMIN.UNLOCK.NOTHING.text(Map.of("target", target)));
            }
            List<String> parts = new ArrayList<>();
            if (lifted.any()) {
                parts.add(blocksText(lifted));
            }
            if (captchaLifted) {
                parts.add(Config.TEXTS.ADMIN.ADMIN.UNLOCK.CAPTCHA.text());
            }
            return List.of(Config.TEXTS.ADMIN.ADMIN.UNLOCK.DONE.text(Map.of("target", target, "blocks", String.join(", ", parts))));
        });
    }

    private String date(long epochMillis) {
        return messages.formats().date(epochMillis);
    }
}
