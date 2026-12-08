package ru.privatenull.pnauth.command;

import static ru.privatenull.pnauth.command.CommandSupport.completed;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import ru.privatenull.pnauth.api.AddonStorage;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.config.texts.PrefsTexts;
import ru.privatenull.pnauth.service.preference.PlayerPrefs;

/**
 * /auth session и /auth notices: игрок сам включает и выключает вход по сессии и сообщения бота.
 * Чужой переключатель смотрит и меняет тот, у кого есть право {@code pnauth.admin.commands.prefs}.
 */
final class PrefsCommand {
    static final String ADMIN_PERMISSION = "pnauth.admin.commands.prefs";

    private final CommandSupport support;
    private final AuthApi api;
    private final AccountLookup accounts;

    PrefsCommand(CommandSupport support, AccountLookup accounts) {
        this.support = support;
        this.api = support.api;
        this.accounts = accounts;
    }

    /** {@code key} — {@link PlayerPrefs#SESSION} или {@link PlayerPrefs#NOTICES}. */
    CompletionStage<List<String>> run(AuthCommandRequest request, String key, List<String> args) {
        PrefsTexts texts = Config.TEXTS.ADMIN.ADMIN.PREFS;
        boolean session = PlayerPrefs.SESSION.equals(key);
        Boolean value = null;
        String target = null;
        for (String argument : args) {
            String word = argument.toLowerCase(Locale.ROOT);
            if (word.equals("on") || word.equals("off")) {
                value = word.equals("on");
            } else if (target == null) {
                target = argument;
            } else {
                return completed((session ? texts.USAGE_SESSION : texts.USAGE_NOTICES).text());
            }
        }
        UUID own = request.uniqueId();
        if (target == null && own == null) {
            return completed(texts.UNKNOWN_PLAYER.text());
        }
        if (target == null && !api.isAuthenticated(own)) {
            return completed(Config.TEXTS.COMMANDS.RESULT.NOT_AUTHENTICATED.text());
        }
        if (target != null && !request.hasPermission(ADMIN_PERMISSION)) {
            return completed(Config.TEXTS.COMMANDS.NO_PERMISSION.text());
        }
        if (session && !Config.METHODS.SESSION.ENABLED) {
            return completed(texts.SESSION_DISABLED.text());
        }
        if (target == null && value != null && session && !Config.METHODS.SESSION.PLAYER_CHOICE) {
            return completed(texts.NOT_ALLOWED.text());
        }
        boolean byDefault = session ? Config.METHODS.SESSION.DEFAULT_ON : Config.MESSENGERS.PROTECTION.NOTICES_DEFAULT_ON;
        Boolean wanted = value;
        String name = target;
        CompletableFuture<UUID> who = name == null
            ? CompletableFuture.completedFuture(own)
            : CompletableFuture.supplyAsync(() -> accounts.accountId(name).orElse(null), accounts.executor());
        AddonStorage store = api.addonStorage(PlayerPrefs.NAMESPACE);
        return who.thenCompose(id -> {
            if (id == null) {
                return completed(Config.TEXTS.COMMANDS.PLAYER_NOT_FOUND.text());
            }
            String shown = name != null ? name : request.username();
            CompletableFuture<Boolean> now = wanted != null
                ? store.put(id, key, wanted ? "on" : "off").thenApply(done -> wanted)
                : store.get(id, key).thenApply(found -> found.map(text -> !"off".equals(text)).orElse(byDefault));
            return now.thenApply(on -> List.of((session ? texts.SESSION_STATE : texts.NOTICES_STATE).text(Map.of(
                "player", shown, "state", (on ? texts.ON : texts.OFF).text()))));
        }).exceptionally(error -> {
            support.logFailure(key, error);
            return List.of(Config.TEXTS.COMMANDS.OPERATION_ERROR.text());
        });
    }
}
