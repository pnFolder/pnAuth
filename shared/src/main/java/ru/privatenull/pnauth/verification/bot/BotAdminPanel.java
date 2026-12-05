package ru.privatenull.pnauth.verification.bot;

import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.verification.bot.ChatBot.Button;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.verification.bot.Banners.Banner;

/** Админ-панель в боте: поиск игрока, действия над ним и роли. */
final class BotAdminPanel {
    private final ChatBot bot;

    BotAdminPanel(ChatBot bot) {
        this.bot = bot;
    }

    private String roleName(BotAdmins.Role role) {
        return switch (role) {
            case OWNER -> bot.texts.roleOwner.joined();
            case SUPER -> bot.texts.roleSuper.joined();
            default -> bot.texts.roleAdmin.joined();
        };
    }

    /** Кнопки {@code a:...}: роль проверяется заново на каждое нажатие. */
    void button(String chat, String messageId, String data) {
        String[] parts = data.split(":");
        bot.admins.role(chat).thenAccept(role -> {
            if (!role.atLeast(BotAdmins.Role.ADMIN)) {
                bot.reply(chat, bot.texts.adminDenied.joined(), Map.of()).exceptionally(bot::failed);
                return;
            }
            Button back = new Button(bot.buttons.back, "a:menu");
            switch (parts[0]) {
                case "menu" -> {
                    List<List<Button>> rows = new ArrayList<>();
                    rows.add(List.of(new Button(bot.buttons.find, "a:find")));
                    if (role.atLeast(BotAdmins.Role.SUPER)) {
                        rows.add(List.of(new Button(bot.buttons.admins, "a:list")));
                    }
                    rows.add(List.of(new Button(bot.buttons.accounts, "l")));
                    bot.show(Banner.ADMIN, chat, messageId, bot.fill(bot.texts.adminMenu.joined(), Map.of("role", roleName(role))), rows);
                }
                case "find" -> {
                    bot.awaiting.put(chat, bot.await(ChatBot.Input.PLAYER, null));
                    bot.show(chat, messageId, bot.fill(bot.texts.adminAskPlayer.joined(), Map.of()), List.of(List.of(back)));
                }
                case "p" -> player(chat, messageId, bot.name(UUID.fromString(parts[1])));
                case "kick", "reset", "unlink" -> bot.show(chat, messageId, bot.fill(
                        ("kick".equals(parts[0]) ? bot.texts.confirmKick : "reset".equals(parts[0]) ? bot.texts.confirmReset
                            : bot.texts.unlinkAsk).joined(), Map.of("player", bot.name(UUID.fromString(parts[1])))),
                    List.of(List.of(new Button(bot.buttons.yes, "a:do" + parts[0] + ":" + parts[1]),
                        new Button(bot.buttons.back, "a:p:" + parts[1]))));
                case "dokick", "doreset", "dounlink" -> run(chat, parts[0].substring(2), UUID.fromString(parts[1]))
                    .thenCompose(result -> bot.reply(chat, result.message(), Map.of()))
                    .exceptionally(bot::failed);
                case "list" -> list(chat, messageId, role);
                case "add" -> {
                    if (role.atLeast(BotAdmins.Role.SUPER)) {
                        bot.awaiting.put(chat, bot.await(ChatBot.Input.ADMIN_ID, null));
                        bot.show(chat, messageId, bot.fill(bot.texts.adminAskId.joined(), Map.of()), List.of(List.of(back)));
                    }
                }
                case "set" -> bot.admins.set(chat, parts[2], BotAdmins.Role.of(parts[1])).thenCompose(done -> {
                    if (done) {
                        bot.logger.info(bot.displayName + ": " + chat + " выдал " + parts[2] + " роль " + parts[1]);
                    }
                    return bot.reply(chat, done ? bot.texts.adminDone.joined() : bot.texts.adminDenied.joined(), Map.of());
                }).thenRun(() -> list(chat, null, role)).exceptionally(bot::failed);
                default -> {
                }
            }
        }).exceptionally(bot::failed);
    }

    void player(String chat, String messageId, String wanted) {
        bot.admins.role(chat).thenCompose(role -> {
            if (!role.atLeast(BotAdmins.Role.ADMIN)) {
                return bot.reply(chat, bot.texts.adminDenied.joined(), Map.of());
            }
            return CompletableFuture.supplyAsync(() -> bot.lookup.apply(wanted), bot.executor).thenAccept(found -> {
                if (found.isEmpty()) {
                    bot.show(chat, messageId, bot.fill(bot.texts.adminNoPlayer.joined(), Map.of("player", wanted)),
                        List.of(List.of(new Button(bot.buttons.find, "a:find"), new Button(bot.buttons.back, "a:menu"))));
                    return;
                }
                UUID id = found.get();
                Map<String, String> info = bot.info(id);
                Map<String, String> values = Map.of(
                    "player", info.get("name"),
                    "online", bot.players.online(id) ? bot.texts.online.joined() : bot.texts.offline.joined(),
                    "last_login", info.get("lastLogin"),
                    "ip", info.get("ip"));
                String text = bot.fill(bot.texts.adminPlayer.joined(), values);
                List<List<Button>> rows = new ArrayList<>();
                rows.add(List.of(new Button(bot.buttons.kick, "a:kick:" + id), new Button(bot.buttons.refresh, "a:p:" + id)));
                if (role.atLeast(BotAdmins.Role.SUPER)) {
                    rows.add(List.of(new Button(bot.buttons.reset, "a:reset:" + id), new Button(bot.buttons.unlink, "a:unlink:" + id)));
                }
                rows.add(List.of(new Button(bot.buttons.find, "a:find"), new Button(bot.buttons.back, "a:menu")));
                bot.showCard(null, chat, messageId, bot.fill(bot.texts.adminPlayerCard.joined(), values), text, rows);
            }).thenApply(done -> "");
        }).exceptionally(bot::failed);
    }

    /** Итог действия админа: готовый текст и, для сброса, новый пароль. */
    record Outcome(String message, String password) {
    }

    CompletableFuture<Outcome> run(String chat, String what, UUID target) {
        return bot.admins.role(chat).thenCompose(role -> {
            boolean allowed = "kick".equals(what) ? role.atLeast(BotAdmins.Role.ADMIN) : role.atLeast(BotAdmins.Role.SUPER);
            if (!allowed) {
                return CompletableFuture.completedFuture(new Outcome(bot.fill(bot.texts.adminDenied.joined(), Map.of()), null));
            }
            String player = bot.name(target);
            bot.logger.info(bot.displayName + ": админ " + chat + " — " + what + " " + player);
            return switch (what) {
                case "kick" -> {
                    boolean kicked = bot.players.kick(target, Config.TEXTS.MESSENGERS.LINK.KICKED.text(Map.of("service", bot.displayName)));
                    yield CompletableFuture.completedFuture(new Outcome(
                        bot.fill((kicked ? bot.texts.kicked : bot.texts.notOnline).joined(), Map.of("player", player)), null));
                }
                case "reset" -> {
                    String password = bot.randomPassword();
                    yield bot.api.adminChangePassword(player, password).thenApply(result -> result == AuthResult.SUCCESS
                        ? new Outcome(bot.fill(bot.texts.passwordReset.joined(), Map.of("player", player, "password", password)), password)
                        : new Outcome(bot.fill(bot.texts.failed.joined(), Map.of()), null));
                }
                default -> bot.unlink(target).thenApply(removed -> new Outcome(bot.fill(
                    (removed ? bot.texts.unlinked : bot.texts.adminNothingLinked).joined(), Map.of("player", player)), null));
            };
        });
    }

    private void list(String chat, String messageId, BotAdmins.Role role) {
        if (!role.atLeast(BotAdmins.Role.SUPER)) {
            return;
        }
        bot.admins.list().thenAccept(entries -> {
            StringBuilder list = new StringBuilder();
            List<List<Button>> rows = new ArrayList<>();
            for (BotAdmins.Entry entry : entries) {
                list.append(list.length() == 0 ? "" : "\n").append(entry.id()).append(" — ")
                    .append(roleName(entry.role())).append(entry.fixed() ? " 🔒" : "");
                if (!entry.fixed() && role.manages(entry.role())) {
                    rows.add(List.of(new Button("✖ " + entry.id(), "a:set:NONE:" + entry.id())));
                }
            }
            rows.add(List.of(new Button(bot.buttons.addAdmin, "a:add"), new Button(bot.buttons.back, "a:menu")));
            bot.show(chat, messageId, bot.fill(bot.texts.adminList.joined(), Map.of("list", list.toString())), rows);
        }).exceptionally(bot::failed);
    }

    void askRole(String chat, String id) {
        if (!id.matches("-?\\d{3,20}")) {
            bot.awaiting.put(chat, bot.await(ChatBot.Input.ADMIN_ID, null));
            bot.reply(chat, bot.texts.adminAskId.joined(), Map.of()).exceptionally(bot::failed);
            return;
        }
        bot.admins.role(chat).thenAccept(role -> {
            List<Button> choices = new ArrayList<>();
            for (BotAdmins.Role option : BotAdmins.Role.values()) {
                if (role.manages(option)) {
                    choices.add(new Button(roleName(option), "a:set:" + option.name() + ":" + id));
                }
            }
            bot.show(chat, null, bot.fill(bot.texts.adminAskRole.joined(), Map.of("id", id)),
                choices.isEmpty() ? List.of() : List.of(choices, List.of(new Button(bot.buttons.back, "a:menu"))));
        }).exceptionally(bot::failed);
    }
}
