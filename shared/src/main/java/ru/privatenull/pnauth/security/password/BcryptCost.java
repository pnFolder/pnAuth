package ru.privatenull.pnauth.security.password;

import at.favre.lib.crypto.bcrypt.BCrypt;
import ru.privatenull.pnauth.config.files.SecurityFile;

import java.util.function.IntToLongFunction;

/**
 * Подбор стоимости bcrypt под железо: {@code hashing.bcrypt-target-ms} — за сколько миллисекунд должен
 * считаться один хеш. Замер идёт один раз при загрузке настроек, результат помнится; 0 — стоимость
 * берётся из {@code bcrypt-cost} как раньше.
 */
public final class BcryptCost {
    private static final System.Logger LOG = System.getLogger("pnAuth");
    /** Ниже и выше подбор не уходит: слишком дёшево — бессмысленно, слишком дорого — вход зависнет. */
    static final int AUTO_MIN = 10;
    static final int AUTO_MAX = 20;
    private static final int PROBE_COST = 10;

    private static volatile int pickedFor;
    private static volatile int picked;

    private BcryptCost() {
    }

    /** Стоимость для новых паролей и проверки «пора ли пересчитать хеш». */
    public static int effective(SecurityFile.Hashing hashing) {
        int target = hashing.BCRYPT_TARGET_MS;
        return target > 0 && pickedFor == target ? picked : hashing.BCRYPT_COST;
    }

    /** Подбирает стоимость, если задано время; повторный вызов с тем же временем ничего не меряет. */
    public static void calibrate(SecurityFile.Hashing hashing) {
        int target = hashing.BCRYPT_TARGET_MS;
        if (target <= 0 || pickedFor == target) {
            return;
        }
        int cost = pick(BcryptCost::probeMillis, target);
        picked = cost;
        pickedFor = target;
        LOG.log(System.Logger.Level.INFO, "bcrypt: цель " + target + " мс, выбрана стоимость " + cost
            + " (hashing.bcrypt-cost " + hashing.BCRYPT_COST + " не используется, пока задан bcrypt-target-ms)");
    }

    /**
     * Самая большая стоимость, при которой хеш укладывается в {@code targetMs}. Время хеша растёт вдвое с каждой
     * единицей стоимости, поэтому хватает одного замера: {@code probe} даёт миллисекунды на {@link #PROBE_COST}.
     */
    static int pick(IntToLongFunction probe, int targetMs) {
        long base = Math.max(1, probe.applyAsLong(PROBE_COST));
        int cost = PROBE_COST;
        while (cost < AUTO_MAX && base * (1L << (cost + 1 - PROBE_COST)) <= targetMs) {
            cost++;
        }
        while (cost > AUTO_MIN && base * (1L << (cost - PROBE_COST)) > targetMs) {
            cost--;
        }
        return Math.max(AUTO_MIN, cost);
    }

    /** Время одного хеша в мс: сначала прогрев JIT, потом лучший из трёх замеров. */
    private static long probeMillis(int cost) {
        char[] password = "pnAuth-calibration".toCharArray();
        BCrypt.withDefaults().hashToString(6, password);
        long best = Long.MAX_VALUE;
        for (int attempt = 0; attempt < 3; attempt++) {
            long started = System.nanoTime();
            BCrypt.withDefaults().hashToString(cost, password);
            best = Math.min(best, (System.nanoTime() - started) / 1_000_000);
        }
        return best;
    }

    /** Забыть замер (для тестов). */
    static void reset() {
        pickedFor = 0;
        picked = 0;
    }
}
