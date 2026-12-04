package ru.privatenull.pnauth.verification.bot;

import ru.privatenull.pnauth.config.Config;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.verification.DefaultVerificationService;
import ru.privatenull.pnauth.message.Messages;

/** Действия мини-приложения: те же, что у кнопок, с той же проверкой прав. */
final class BotMiniApp {
    private final ChatBot bot;
    private final BotAdminPanel admin;

    BotMiniApp(ChatBot bot, BotAdminPanel admin) {
        this.bot = bot;
        this.admin = admin;
    }

    /** Текст без разметки бота: для всплывающих окон приложения. */
    private static Map<String, Object> note(String text) {
        return Map.of("message", text.replaceAll("<[^>]+>", ""));
    }

    /**
     * Всё, что умеет мини-приложение. {@code chat} — проверенный по подписи пользователь; чужой аккаунт и чужие
     * права здесь проверяются так же, как у кнопок.
     */
    CompletableFuture<Map<String, Object>> handle(String chat, Map<String, String> args) {
        String action = args.getOrDefault("action", "");
        switch (action) {
            case "state" -> {
                return appState(chat);
            }
            case "find" -> {
                return bot.admins.role(chat).thenCompose(role -> {
                    if (!role.atLeast(BotAdmins.Role.ADMIN)) {
                        return CompletableFuture.completedFuture(note(bot.texts.adminDenied.joined()));
                    }
                    Optional<UUID> found = bot.lookup.apply(args.getOrDefault("name", "").trim());
                    return found.isEmpty() ? CompletableFuture.completedFuture(Map.<String, Object>of())
                        : bot.account(found.get()).thenApply(value -> Map.<String, Object>of("account", value));
                });
            }
            case "adminAdd", "adminRemove" -> {
                BotAdmins.Role wanted = "adminAdd".equals(action) ? BotAdmins.Role.of(args.getOrDefault("role", ""))
                    : BotAdmins.Role.NONE;
                String id = args.getOrDefault("id", "").trim();
                if (!id.matches("-?\\d{3,20}") || "adminAdd".equals(action) && wanted == BotAdmins.Role.NONE) {
                    return CompletableFuture.completedFuture(note(bot.texts.failed.joined()));
                }
                return bot.admins.set(chat, id, wanted).thenApply(done -> note((done ? bot.texts.adminDone : bot.texts.adminDenied).joined()));
            }
            default -> {
            }
        }
        UUID target;
        try {
            target = UUID.fromString(args.getOrDefault("player", ""));
        } catch (IllegalArgumentException invalid) {
            return CompletableFuture.completedFuture(note(bot.texts.failed.joined()));
        }
        if (action.startsWith("admin")) {
            return admin.run(chat, action.substring(5).toLowerCase(Locale.ROOT), target).thenApply(outcome -> {
                Map<String, Object> result = new LinkedHashMap<>(note(outcome.message()));
                if (outcome.password() != null) {
                    result.put("password", outcome.password());
                }
                return result;
            });
        }
        return bot.owns(chat, target).thenCompose(owned -> {
            if (!owned) {
                return CompletableFuture.completedFuture(note(bot.fill(bot.texts.notLinked.joined(), Map.of())));
            }
            String player = bot.name(target);
            switch (action) {
                case "kick" -> {
                    boolean kicked = bot.players.kick(target, Messages.LINK.KICKED.text(Map.of("service", bot.displayName)));
                    return CompletableFuture.completedFuture(
                        note(bot.fill((kicked ? bot.texts.kicked : bot.texts.notOnline).joined(), Map.of("player", player))));
                }
                case "confirm" -> {
                    return bot.binding(target).thenCompose(binding -> {
                        Map<String, String> meta = new LinkedHashMap<>(binding.orElseThrow().metadata());
                        boolean on = !"false".equals(meta.get(DefaultVerificationService.CONFIRM_LOGIN));
                        meta.put(DefaultVerificationService.CONFIRM_LOGIN, Boolean.toString(!on));
                        return bot.verification.bind(target, bot.id(), binding.orElseThrow().target(), meta);
                    }).thenApply(done -> Map.<String, Object>of());
                }
                case "reset" -> {
                    String password = bot.randomPassword();
                    return bot.api.adminChangePassword(player, password).thenApply(result -> result == AuthResult.SUCCESS
                        ? Map.<String, Object>of("password", password) : note(bot.texts.failed.joined()));
                }
                case "password" -> {
                    String password = args.getOrDefault("password", "");
                    return bot.newPassword(player, password).thenApply(refusal -> note(bot.fill(
                        refusal == null ? bot.texts.passwordChanged.joined() : refusal, Map.of("player", player))));
                }
                case "unlink" -> {
                    if (!Config.MESSENGERS.LINK.unlinkInBot(bot.id())) {
                        return CompletableFuture.completedFuture(note(bot.texts.unlinkByAdmin.joined()));
                    }
                    return bot.unlink(target).thenApply(done -> note(bot.fill(bot.texts.unlinked.joined(), Map.of("player", player))));
                }
                default -> {
                    return CompletableFuture.completedFuture(note(bot.texts.failed.joined()));
                }
            }
        });
    }

    private CompletableFuture<Map<String, Object>> appState(String chat) {
        return bot.chats.entries(chat).thenCompose(linked -> {
            List<CompletableFuture<Map<String, Object>>> accounts = new ArrayList<>();
            for (String key : linked.keySet()) {
                UUID playerId = UUID.fromString(key);
                accounts.add(bot.owns(chat, playerId).thenCompose(owned -> owned
                    ? bot.account(playerId) : CompletableFuture.completedFuture(null)));
            }
            return CompletableFuture.allOf(accounts.toArray(new CompletableFuture<?>[0]))
                .thenCompose(done -> bot.admins.role(chat))
                .thenCompose(role -> {
                    Map<String, Object> state = new LinkedHashMap<>();
                    state.put("accounts", accounts.stream().map(CompletableFuture::join)
                        .filter(Objects::nonNull).toList());
                    state.put("role", role.name());
                    state.put("canUnlink", Config.MESSENGERS.LINK.unlinkInBot(bot.id()));
                    if (!role.atLeast(BotAdmins.Role.SUPER)) {
                        return CompletableFuture.completedFuture(state);
                    }
                    state.put("grantable", Arrays.stream(BotAdmins.Role.values())
                        .filter(role::manages).map(Enum::name).toList());
                    return bot.admins.list().thenApply(entries -> {
                        state.put("admins", entries.stream().map(entry -> Map.of(
                            "id", entry.id(), "role", entry.role().name(), "fixed", entry.fixed(),
                            "removable", !entry.fixed() && role.manages(entry.role()))).toList());
                        return state;
                    });
                });
        });
    }
}
