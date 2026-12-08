package ru.privatenull.pnauth.command;

import ru.privatenull.pnauth.config.Config;
import static ru.privatenull.pnauth.command.CommandSupport.normalize;
import static ru.privatenull.pnauth.command.CommandSupport.completed;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.Function;
import net.kyori.adventure.util.TriState;
import ru.privatenull.pnauth.config.files.MessengersFile;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.GhastCard;
import ru.privatenull.pnauth.verification.VerificationBinding;
import ru.privatenull.pnauth.verification.bot.ChatBot;
import ru.privatenull.pnauth.verification.bot.GameLink;
import ru.privatenull.pnauth.message.Message;

/** /link: статус привязок, привязка, подтверждение и отвязка. */
final class LinkCommand {
    private final AuthApi api;
    private final AuthMessages messages;
    private volatile Map<String, GameLink> bots = Map.of();

    LinkCommand(CommandSupport support) {
        this.api = support.api;
        this.messages = support.messages;
    }

    /** Подключает ботов (Telegram, VK, Discord) к команде /link; пустой список — привязка выключена. */
    void bots(List<? extends GameLink> list) {
        Map<String, GameLink> map = new LinkedHashMap<>();
        for (GameLink bot : list) {
            map.put(bot.id(), bot);
        }
        this.bots = Collections.unmodifiableMap(map);
    }

    Map<String, GameLink> bots() {
        return bots;
    }

    /** Можно ли этому игроку отвязать мессенджер командой: настройка и право. */
    private boolean mayUnlink(String service, Function<String, TriState> permissions) {
        TriState value = permissions == null ? TriState.NOT_SET : permissions.apply(MessengersFile.Link.unlinkNode(service));
        return Config.MESSENGERS.LINK.unlinkInGame(service) && Config.MESSENGERS.LINK.unlinkAccess().allows(value);
    }

    /** Строка привязки: с кнопкой «Отвязать», только если это разрешено в игре. */
    private String linkedLine(GameLink bot, VerificationBinding binding,
                              Function<String, TriState> permissions) {
        return (mayUnlink(bot.id(), permissions) ? Config.TEXTS.MESSENGERS.LINK.STATUS_LINKED : Config.TEXTS.MESSENGERS.LINK.STATUS_LOCKED).text(Map.of(
            "service", bot.displayName(),
            "id", bot.id(),
            "account", binding.metadata().getOrDefault(ChatBot.ACCOUNT, bot.displayName())));
    }

    /** Короткие имена мессенджеров в /link. */
    static String service(String argument) {
        return switch (argument) {
            case "tg", "тг", "telegram", "телеграм" -> "telegram";
            case "vk", "вк", "vkontakte" -> "vk";
            case "ds", "discord", "дискорд" -> "discord";
            default -> argument;
        };
    }

    /** /link: статус привязок, /link <мессенджер>, /link accept, /link deny, /link remove <мессенджер>. */
    CompletionStage<List<String>> run(UUID uniqueId, List<String> args,
                                              Function<String, TriState> permissions) {
        if (!api.isAuthenticated(uniqueId)) {
            return completed(Config.TEXTS.COMMANDS.RESULT.NOT_AUTHENTICATED.text());
        }
        Map<String, GameLink> all = bots;
        if (all.isEmpty()) {
            return completed(Config.TEXTS.MESSENGERS.LINK.DISABLED.text());
        }
        String action = args.isEmpty() ? "" : normalize(args.get(0));
        String services = String.join(" | ", all.keySet());
        switch (action) {
            case "" -> {
                return api.verification().bindings(uniqueId).thenApply(bindings -> {
                    List<String> lines = new ArrayList<>();
                    for (GameLink bot : all.values()) {
                        Map<String, String> values = new HashMap<>();
                        values.put("service", bot.displayName());
                        values.put("id", bot.id());
                        bindings.stream().filter(found -> bot.id().equals(found.providerId())).findFirst().ifPresentOrElse(
                            found -> lines.add(linkedLine(bot, found, permissions)),
                            () -> lines.add(Config.TEXTS.MESSENGERS.LINK.STATUS_FREE.text(values)));
                    }
                    return lines;
                });
            }
            case "accept" -> {
                GameLink waiting = all.values().stream().filter(bot -> bot.hasPending(uniqueId)).findFirst().orElse(null);
                if (waiting == null) {
                    return completed(Config.TEXTS.MESSENGERS.LINK.NO_PENDING.text());
                }
                return waiting.accept(uniqueId).thenApply(accepted -> accepted
                    ? List.<String>of()
                    : List.of(Config.TEXTS.MESSENGERS.LINK.NO_PENDING.text()));
            }
            case "deny" -> {
                boolean denied = false;
                for (GameLink bot : all.values()) {
                    denied |= bot.deny(uniqueId);
                }
                return completed((denied ? Config.TEXTS.MESSENGERS.LINK.DENIED : Config.TEXTS.MESSENGERS.LINK.NO_PENDING).text());
            }
            case "remove", "unlink" -> {
                GameLink bot = args.size() == 2 ? all.get(service(normalize(args.get(1)))) : null;
                if (bot == null) {
                    return completed(Config.TEXTS.MESSENGERS.LINK.USAGE.text(Map.of("services", services)));
                }
                Map<String, String> values = Map.of("service", bot.displayName(), "id", bot.id());
                if (!mayUnlink(bot.id(), permissions)) {
                    // Запрещено настройкой — говорим, где можно; не хватает права — обычный отказ.
                    if (Config.MESSENGERS.LINK.unlinkInGame(bot.id())) {
                        return completed(Config.TEXTS.COMMANDS.NO_PERMISSION.text());
                    }
                    Message where = Config.MESSENGERS.LINK.unlinkInBot(bot.id()) ? Config.TEXTS.MESSENGERS.LINK.UNLINK_IN_BOT
                        : Config.TEXTS.MESSENGERS.LINK.UNLINK_BY_ADMIN;
                    return completed(where.text(values));
                }
                return bot.unlink(uniqueId).thenApply(removed ->
                    List.of((removed ? Config.TEXTS.MESSENGERS.LINK.REMOVED : Config.TEXTS.MESSENGERS.LINK.NOT_LINKED).text(values)));
            }
            default -> {
                GameLink bot = args.size() == 1 ? all.get(service(action)) : null;
                if (bot == null) {
                    return completed(Config.TEXTS.MESSENGERS.LINK.USAGE.text(Map.of("services", services)));
                }
                if (!bot.ready()) {
                    return completed(Config.TEXTS.MESSENGERS.LINK.STARTING.text(Map.of("service", bot.displayName())));
                }
                // Уже привязан — показываем привязку, а не новый код; код ещё действует — тот же самый.
                return bot.binding(uniqueId).thenCompose(found -> {
                    if (found.isPresent()) {
                        return CompletableFuture.completedFuture(List.of(linkedLine(bot, found.get(), permissions)));
                    }
                    String waiting = bot.pendingAccount(uniqueId);
                    if (waiting != null) {
                        return CompletableFuture.completedFuture(List.of(Config.TEXTS.MESSENGERS.LINK.CONFIRM.linkCard(uniqueId, GhastCard.Mood.IDLE, Map.of("account", waiting, "service", bot.displayName(), "id", bot.id()), Config.MESSENGERS.LINK.FIGURE)));
                    }
                    var settings = Config.MESSENGERS.bot(bot.id());
                    if (settings != null && !settings.LINKS_OPEN) {
                        // Бот всё равно не примет код: не выдаём его, а говорим об этом сразу.
                        return CompletableFuture.completedFuture(
                            List.of(Config.TEXTS.MESSENGERS.LINK.CLOSED.text(Map.of("service", bot.displayName()))));
                    }
                    return bot.issueCode(uniqueId).thenApply(code -> List.of(Config.TEXTS.MESSENGERS.LINK.CODE.linkCard(uniqueId, GhastCard.Mood.IDLE, Map.of(
                            "code", code,
                            "service", bot.displayName(),
                            "id", bot.id(),
                            "url", bot.openUrl(code),
                            "hint", bot.openHint(),
                            "minutes", Integer.toString(bot.codeMinutesLeft(uniqueId))), Config.MESSENGERS.LINK.FIGURE)));
                });
            }
        }
    }
}
