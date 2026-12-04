package ru.privatenull.pnauth.security;


import ru.privatenull.pnauth.config.files.LoginMethodsFile;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Защита капчи от перебора. Считает ошибки по IP, поэтому перезаход и смена ника счёт не сбрасывают.
 * Каждая следующая блокировка длиннее прежней. Хранится в памяти: перезапуск всё снимает.
 */
public final class CaptchaGuard {
    private final LoginMethodsFile.Protection settings;
    private final Clock clock;
    private final Map<String, Record> records = new ConcurrentHashMap<>();

    private volatile SharedLimits shared;

    /** Блокировка за капчу действует на всех прокси; длина растёт по счёту того прокси, где ошибались. */
    public CaptchaGuard share(SharedLimits limits) {
        this.shared = limits;
        return this;
    }

    public CaptchaGuard(LoginMethodsFile.Protection settings, Clock clock) {
        this.settings = settings;
        this.clock = clock;
    }

    private static final class Record {
        private String name = "";
        private int failures;
        private int rerolls;
        private int strikes;
        private long windowStart;
        private long blockedUntil;
    }

    /** Одна заблокированная запись для администратора. */
    public record Block(String ip, String name, long seconds, int strikes) {
    }

    public long blockedSeconds(String ip) {
        SharedLimits network = shared;
        long there = network == null || ip == null || !settings.ENABLED || settings.IGNORE_IPS.contains(ip)
            ? 0 : network.seconds("captcha", ip);
        return Math.max(there, blockedHere(ip));
    }

    private synchronized long blockedHere(String ip) {
        Record record = ip == null ? null : records.get(ip);
        long left = record == null ? 0 : record.blockedUntil - clock.millis();
        return left > 0 ? (left + 999) / 1000 : 0;
    }

    /** Неверный ответ. Возвращает true, если после него адрес заблокирован. */
    public synchronized boolean failure(String ip, String name) {
        Record record = record(ip, name);
        if (record == null) {
            return false;
        }
        if (++record.failures < settings.MAX_FAILURES) {
            return false;
        }
        int step = Math.min(record.strikes, settings.blockTimes().size() - 1);
        record.blockedUntil = clock.millis() + settings.blockTimes().get(step).toMillis();
        record.strikes++;
        record.failures = 0;
        record.rerolls = 0;
        if (shared != null) {
            shared.hold("captcha", ip, record.blockedUntil, record.name);
        }
        return true;
    }

    /** Задание брошено без ответа: первые несколько раз бесплатно, дальше это ошибка. */
    public synchronized boolean reroll(String ip, String name) {
        Record record = record(ip, name);
        return record != null && ++record.rerolls > settings.FREE_REROLLS && failure(ip, name);
    }

    /** Сколько ошибок осталось до блокировки. */
    public synchronized int left(String ip) {
        Record record = ip == null ? null : records.get(ip);
        return settings.MAX_FAILURES - (record == null ? 0 : record.failures);
    }

    /** Капча пройдена: ошибки прощаются, но номер следующей блокировки помнится. */
    public synchronized void success(String ip) {
        Record record = ip == null ? null : records.get(ip);
        if (record != null) {
            record.failures = 0;
            record.rerolls = 0;
        }
    }

    /** Снимает всё по IP или по нику; true, если было что снимать. */
    public synchronized boolean reset(String nameOrIp) {
        String target = nameOrIp.toLowerCase(Locale.ROOT);
        if (shared != null) {
            // По IP снимается во всей сети; по нику — то, что знает этот прокси.
            shared.release("captcha", nameOrIp);
            records.forEach((ip, record) -> {
                if (record.name.equalsIgnoreCase(target)) {
                    shared.release("captcha", ip);
                }
            });
        }
        return records.entrySet().removeIf(entry -> entry.getKey().equalsIgnoreCase(target)
            || entry.getValue().name.equalsIgnoreCase(target));
    }

    public synchronized List<Block> blocked() {
        List<Block> result = new ArrayList<>();
        records.forEach((ip, record) -> {
            long seconds = blockedHere(ip);
            if (seconds > 0) {
                result.add(new Block(ip, record.name, seconds, record.strikes));
            }
        });
        return result;
    }

    private Record record(String ip, String name) {
        if (!settings.ENABLED || ip == null || settings.IGNORE_IPS.contains(ip)) {
            return null;
        }
        long now = clock.millis();
        // Старые записи убираются здесь же, чтобы память не росла от ботов.
        records.values().removeIf(old -> now - Math.max(old.windowStart, old.blockedUntil)
            > Math.max(settings.FORGET_AFTER.toMillis(), settings.WINDOW.toMillis()));
        Record record = records.computeIfAbsent(ip, key -> new Record());
        if (now - record.windowStart > settings.WINDOW.toMillis()) {
            record.windowStart = now;
            record.failures = 0;
            record.rerolls = 0;
        }
        if (name != null) {
            record.name = name;
        }
        return record;
    }
}
