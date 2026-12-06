package ru.privatenull.pnauth.flow;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Кого держим на экране регистрации, пока он решает, подключать ли защиту (login/2fa.yml → totp.offer).
 * Прокси не переводит такого игрока на сервер, а запоминает, что сделать потом: {@link #end} это делает.
 * Напоминания и оповещения о входе в это время тоже ждут: игрок ещё не «зашёл».
 */
public final class OfferHold {
    private static final Map<UUID, Hold> HOLDS = new ConcurrentHashMap<>();

    private static final class Hold {
        volatile Runnable after;
        final List<Runnable> deferred = new CopyOnWriteArrayList<>();
    }

    private OfferHold() {
    }

    /** Начинает удержание: переход на сервер откладывается до {@link #end}. */
    public static void begin(UUID player) {
        HOLDS.put(player, new Hold());
    }

    public static boolean holding(UUID player) {
        return HOLDS.containsKey(player);
    }

    /** Что сделать, когда удержание кончится; ставит прокси, когда ему пора переводить игрока. */
    public static void after(UUID player, Runnable task) {
        Hold hold = HOLDS.get(player);
        if (hold != null) {
            hold.after = task;
        }
    }

    /** Выполняет сейчас, если игрока не держат, иначе сразу после {@link #end}. */
    public static void whenFree(UUID player, Runnable task) {
        Hold hold = HOLDS.get(player);
        if (hold == null) {
            task.run();
        } else {
            hold.deferred.add(task);
        }
    }

    /** Снимает удержание, переводит игрока и выполняет отложенное. */
    public static void end(UUID player) {
        Hold hold = HOLDS.remove(player);
        if (hold == null) {
            return;
        }
        if (hold.after != null) {
            hold.after.run();
        }
        hold.deferred.forEach(Runnable::run);
    }

    /** Снимает удержание без перехода: регистрация не удалась или игрок вышел. */
    public static void cancel(UUID player) {
        HOLDS.remove(player);
    }
}
