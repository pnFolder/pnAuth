package ru.privatenull.pnauth.verification.bot;

import ru.privatenull.pnauth.api.AddonStorage;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Администраторы бота. Три ступени, каждая умеет всё, что нижняя:
 *
 * <ul>
 *   <li>{@link Role#ADMIN} — найти игрока, посмотреть, кикнуть;</li>
 *   <li>{@link Role#SUPER} — ещё сменить пароль и отвязать мессенджер, выдавать и снимать ADMIN;</li>
 *   <li>{@link Role#OWNER} — ещё выдавать и снимать SUPER.</li>
 * </ul>
 *
 * <p>ID из {@code messengers/common.yml → <мессенджер>.admins} снять из бота нельзя. Выданные в боте лежат в базе
 * pnAuth, поэтому общие для всех прокси с этой базой и переживают перезапуск.
 */
public final class BotAdmins {
    public enum Role {
        NONE, ADMIN, SUPER, OWNER;

        public boolean atLeast(Role other) {
            return ordinal() >= other.ordinal();
        }

        /** Кого может выдать и снять: только тех, кто ниже, и только начиная с SUPER. */
        public boolean manages(Role other) {
            return atLeast(SUPER) && other != NONE && ordinal() > other.ordinal();
        }

        static Role of(String name) {
            try {
                return valueOf(name.trim().toUpperCase(Locale.ROOT));
            } catch (RuntimeException unknown) {
                return NONE;
            }
        }
    }

    /** ID из настроек. */
    public record Config(List<String> owners, List<String> superAdmins, List<String> admins) {
        public static final Config NONE = new Config(List.of(), List.of(), List.of());

        public Config {
            owners = clean(owners);
            superAdmins = clean(superAdmins);
            admins = clean(admins);
        }

        private static List<String> clean(List<String> ids) {
            return ids == null ? List.of() : ids.stream().filter(id -> id != null && !id.isBlank()).map(String::trim).toList();
        }

        Role role(String id) {
            return owners.contains(id) ? Role.OWNER : superAdmins.contains(id) ? Role.SUPER
                : admins.contains(id) ? Role.ADMIN : Role.NONE;
        }
    }

    /** Кто в списке: {@code fixed} — из настроек. */
    public record Entry(String id, Role role, boolean fixed) {
    }

    private static final String OWNER_KEY = "roles";

    private final Config config;
    private final AddonStorage storage;

    public BotAdmins(Config config, AddonStorage storage) {
        this.config = config != null ? config : Config.NONE;
        this.storage = storage;
    }

    public CompletableFuture<Role> role(String id) {
        Role fixed = config.role(id);
        if (fixed != Role.NONE || storage == null) {
            return CompletableFuture.completedFuture(fixed);
        }
        return storage.get(OWNER_KEY, id).thenApply(found -> found.map(Role::of).orElse(Role.NONE));
    }

    public CompletableFuture<List<Entry>> list() {
        CompletableFuture<Map<String, String>> stored = storage == null
            ? CompletableFuture.completedFuture(Map.of()) : storage.entries(OWNER_KEY);
        return stored.thenApply(values -> {
            Map<String, Entry> result = new LinkedHashMap<>();
            config.owners().forEach(id -> result.putIfAbsent(id, new Entry(id, Role.OWNER, true)));
            config.superAdmins().forEach(id -> result.putIfAbsent(id, new Entry(id, Role.SUPER, true)));
            config.admins().forEach(id -> result.putIfAbsent(id, new Entry(id, Role.ADMIN, true)));
            values.forEach((id, name) -> {
                if (Role.of(name) != Role.NONE) {
                    result.putIfAbsent(id, new Entry(id, Role.of(name), false));
                }
            });
            return List.copyOf(result.values());
        });
    }

    /**
     * {@code actor} ставит {@code target} роль; {@link Role#NONE} — снимает. {@code false}, если нельзя:
     * роль не ниже своей, цель из настроек или выше.
     */
    public CompletableFuture<Boolean> set(String actor, String target, Role role) {
        if (storage == null || config.role(target) != Role.NONE || actor.equals(target)) {
            return CompletableFuture.completedFuture(false);
        }
        return role(actor).thenCompose(mine -> role(target).thenCompose(current -> {
            if (current != Role.NONE && !mine.manages(current) || role != Role.NONE && !mine.manages(role)
                || role == Role.NONE && current == Role.NONE) {
                return CompletableFuture.completedFuture(false);
            }
            CompletableFuture<?> change = role == Role.NONE
                ? storage.delete(OWNER_KEY, target)
                : storage.put(OWNER_KEY, target, role.name());
            return change.thenApply(done -> true);
        }));
    }
}
