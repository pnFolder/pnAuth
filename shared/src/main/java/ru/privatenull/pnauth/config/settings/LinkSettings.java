package ru.privatenull.pnauth.config.settings;

import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Привязки к мессенджерам вне ботов: напоминание после входа и серверы только для привязанных.
 *
 * @param remind           напоминать после входа, если привязок нет
 * @param remindDelay      через сколько после входа напомнить
 * @param servers          серверы (в нижнем регистре), куда пускают только с привязкой
 * @param unlink           мессенджер → где отвязывать: game, bot
 * @param unlinkPermission право на отвязку в игре, с {service}; пусто — не нужно
 * @param bypassPermission право, с которым пускает и без привязки; пусто — нет такого права
 */
public record LinkSettings(boolean remind, Duration remindDelay, Set<String> servers, String bypassPermission,
                           Map<String, Set<String>> unlink, String unlinkPermission, boolean figure) {
    public static final LinkSettings DEFAULTS = new LinkSettings(true, Duration.ofSeconds(3), Set.of(), "");

    public LinkSettings(boolean remind, Duration remindDelay, Set<String> servers, String bypassPermission) {
        this(remind, remindDelay, servers, bypassPermission, Map.of(), "", true);
    }

    public LinkSettings {
        remindDelay = remindDelay == null || remindDelay.isNegative() ? Duration.ZERO : remindDelay;
        servers = servers == null ? Set.of() : servers.stream()
            .filter(name -> name != null && !name.isBlank())
            .map(name -> name.trim().toLowerCase(Locale.ROOT))
            .collect(Collectors.toUnmodifiableSet());
        bypassPermission = bypassPermission == null ? "" : bypassPermission.trim();
        unlink = unlink == null ? Map.of() : unlink.entrySet().stream().collect(Collectors.toUnmodifiableMap(
            entry -> entry.getKey().toLowerCase(Locale.ROOT),
            entry -> entry.getValue().stream().map(place -> place.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet())));
        unlinkPermission = unlinkPermission == null ? "" : unlinkPermission.trim();
    }

    /** Мессенджер, которого нет в настройке, отвязывается и в игре, и в боте. */
    private boolean allows(String service, String place) {
        Set<String> places = unlink.get(service.toLowerCase(Locale.ROOT));
        return places == null || places.contains(place);
    }

    public boolean unlinkInGame(String service) {
        return allows(service, "game");
    }

    public boolean unlinkInBot(String service) {
        return allows(service, "bot");
    }

    /** Право на отвязку этого мессенджера в игре; пусто — не нужно. */
    public String unlinkPermission(String service) {
        return unlinkPermission.replace("{service}", service);
    }

    public boolean requiresLink(String server) {
        return server != null && servers.contains(server.toLowerCase(Locale.ROOT));
    }
}
