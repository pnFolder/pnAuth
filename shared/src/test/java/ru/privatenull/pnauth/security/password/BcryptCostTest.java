package ru.privatenull.pnauth.security.password;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.files.SecurityFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BcryptCostTest {
    @AfterEach
    void forget() {
        BcryptCost.reset();
    }

    @Test
    void picksTheBiggestCostThatFitsTheTarget() {
        // Хеш стоимости 10 считается 60 мс: 11 — 120, 12 — 240, 13 — 480.
        assertEquals(12, BcryptCost.pick(cost -> 60, 250));
        assertEquals(13, BcryptCost.pick(cost -> 60, 500));
        assertEquals(10, BcryptCost.pick(cost -> 60, 100), "дальше не лезет: 11 уже 120 мс");
    }

    @Test
    void staysInsideTheAllowedRange() {
        assertEquals(BcryptCost.AUTO_MIN, BcryptCost.pick(cost -> 5000, 50), "медленное железо — не ниже минимума");
        assertEquals(BcryptCost.AUTO_MAX, BcryptCost.pick(cost -> 1, 5000), "быстрое железо — не выше максимума");
    }

    @Test
    void usesConfiguredCostUntilCalibrated() {
        SecurityFile.Hashing hashing = new SecurityFile.Hashing();
        hashing.BCRYPT_COST = 9;
        assertEquals(9, BcryptCost.effective(hashing));
        hashing.BCRYPT_TARGET_MS = 50;
        assertEquals(9, BcryptCost.effective(hashing), "замера ещё не было");
    }

    @Test
    void calibrationMeasuresOnceAndIsUsedForHashing() {
        SecurityFile.Hashing hashing = new SecurityFile.Hashing();
        hashing.BCRYPT_TARGET_MS = 50;
        BcryptCost.calibrate(hashing);
        int cost = BcryptCost.effective(hashing);
        assertEquals(true, cost >= BcryptCost.AUTO_MIN && cost <= BcryptCost.AUTO_MAX);
        hashing.BCRYPT_TARGET_MS = 0;
        assertEquals(hashing.BCRYPT_COST, BcryptCost.effective(hashing), "выключили подбор — снова bcrypt-cost");
    }

    @Test
    void validatesTheTarget() {
        SecurityFile.Hashing hashing = new SecurityFile.Hashing();
        hashing.BCRYPT_TARGET_MS = 10;
        assertThrows(IllegalArgumentException.class, hashing::check);
        hashing.BCRYPT_TARGET_MS = 9000;
        assertThrows(IllegalArgumentException.class, hashing::check);
        hashing.BCRYPT_TARGET_MS = 250;
        hashing.check();
    }
}
