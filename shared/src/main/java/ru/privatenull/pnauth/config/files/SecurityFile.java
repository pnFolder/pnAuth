package ru.privatenull.pnauth.config.files;

import ru.privatenull.pnauth.security.IpRanges;
import ru.privatenull.pnauth.config.FieldCompare;
import java.util.Locale;
import java.util.regex.Pattern;
import ru.privatenull.pnauth.security.password.HashAlgorithm;
import org.pnfolder.pnlibrary.api.config.ConfigComment;

import java.time.Duration;
import java.util.List;

/** Файл {@code папке protection}: пароль, попытки входа, ник, аккаунты на IP, хеширование. */
@ConfigComment({
    "pnAuth: защита — пароль, попытки входа, ник, аккаунты на один IP, хеширование.",
    "Связано: выгонять ли за блокировку — config.yml → login.kick; блокировки 2FA — папке login → totp.",
    "Изменили файл — выполните /auth reload.",
    "Время: 30s, 5m, 2h, 7d; ещё ms, w (недели), mo (месяцы), y (годы). Можно складывать: 1h30m.",
})
public class SecurityFile {
    @ConfigComment("Какой пароль можно поставить.")
    public Password PASSWORD = new Password();

    @ConfigComment("Неверный пароль: сколько попыток и что потом.")
    public Attempts ATTEMPTS = new Attempts();

    @ConfigComment("Сколько ждать, прежде чем снова зайти тем же ником. 0s — не ждать.")
    public RejoinDelay REJOIN_DELAY = new RejoinDelay();

    @ConfigComment("Какой ник можно.")
    public Nickname NICKNAME = new Nickname();

    @ConfigComment("Сколько аккаунтов можно с одного IP.")
    public AccountsPerIp ACCOUNTS_PER_IP = new AccountsPerIp();

    @ConfigComment("Как хранятся пароли. Меняйте, только если знаете зачем.")
    public Hashing HASHING = new Hashing();

    /** Только длина пароля и шаблон ника, без дополнительных проверок и задержек: для Hub без настроек и тестов. */
    public static SecurityFile plain() {
        SecurityFile file = new SecurityFile();
        file.PASSWORD.FORBID_USERNAME = false;
        file.PASSWORD.FORBID_COMMON = false;
        file.PASSWORD.LEAKS.CHECK_ON_REGISTER = false;
        file.PASSWORD.LEAKS.WARN_ON_LOGIN = false;
        file.REJOIN_DELAY.AFTER_FAILED_LOGIN = Duration.ZERO;
        file.NICKNAME.CHECK_ON_JOIN = false;
        file.NICKNAME.REQUIRE_ORIGINAL_CASE = false;
        return file;
    }

    public boolean sameAs(SecurityFile other) {
        return other != null && FieldCompare.same(this, other);
    }

    /** Приводит значения к допустимым и отклоняет то, с чем работать нельзя. */
    public void check() {
        PASSWORD.normalize();
        if (PASSWORD.MIN_LENGTH < 1) {
            throw new IllegalArgumentException("папке protection → password.min-length должен быть больше 0");
        }
        if (PASSWORD.MAX_LENGTH < PASSWORD.MIN_LENGTH) {
            throw new IllegalArgumentException("папке protection → password.max-length меньше min-length");
        }
        if (ATTEMPTS.MAX < 1) {
            throw new IllegalArgumentException("папке protection → attempts.max должен быть больше 0");
        }
        if (ATTEMPTS.LOCKOUT == null || ATTEMPTS.LOCKOUT.isZero() || ATTEMPTS.LOCKOUT.isNegative()) {
            throw new IllegalArgumentException("папке protection → attempts.lockout должен быть больше 0");
        }
        REJOIN_DELAY.AFTER_FAILED_LOGIN = REJOIN_DELAY.delay(REJOIN_DELAY.AFTER_FAILED_LOGIN);
        REJOIN_DELAY.AFTER_PLAY = REJOIN_DELAY.delay(REJOIN_DELAY.AFTER_PLAY);
        if (NICKNAME.PATTERN == null || NICKNAME.PATTERN.isBlank()) {
            throw new IllegalArgumentException("папке protection → nickname.pattern пуст");
        }
        try {
            Pattern.compile(NICKNAME.PATTERN);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("папке protection → nickname.pattern неверен", exception);
        }
        HASHING.check();
        ACCOUNTS_PER_IP.check();
        if (ATTEMPTS.IP_BAN_TIME == null) {
            ATTEMPTS.IP_BAN_TIME = Duration.ZERO;
        } else if (ATTEMPTS.IP_BAN_TIME.isNegative()) {
            throw new IllegalArgumentException("папке protection → attempts.ip-ban-time не может быть отрицательным");
        }
    }

    public static class Password {
        public boolean isValid(String password) {
            return password != null && password.length() >= MIN_LENGTH && password.length() <= MAX_LENGTH;
        }

        public void normalize() {
            FORBIDDEN_WORDS = FORBIDDEN_WORDS == null ? List.of() : List.copyOf(FORBIDDEN_WORDS);
            MIN_DIGITS = Math.max(0, MIN_DIGITS);
            MIN_LETTERS = Math.max(0, MIN_LETTERS);
            LEAKS = LEAKS == null ? new Leaks() : LEAKS;
            LEAKS.normalize();
        }

        @ConfigComment("Длина от и до, включительно.")
        public int MIN_LENGTH = 8;

        @ConfigComment("Самый длинный пароль, который можно поставить.")
        public int MAX_LENGTH = 64;

        @ConfigComment("При регистрации ввести пароль дважды.")
        public boolean REPEAT_ON_REGISTER = true;

        @ConfigComment("Запретить пароль с ником игрока (и ником задом наперёд).")
        public boolean FORBID_USERNAME = true;

        @ConfigComment("Запретить частые пароли (qwerty123, password) и вида aaaaaaaa, 12345678.")
        public boolean FORBID_COMMON = true;

        @ConfigComment("Запретить пароль только из цифр, например 20081999.")
        public boolean FORBID_ONLY_DIGITS = false;

        @ConfigComment("Сколько цифр нужно минимум. 0 — не требовать.")
        public int MIN_DIGITS = 0;

        @ConfigComment("Сколько букв нужно минимум. 0 — не требовать.")
        public int MIN_LETTERS = 0;

        @ConfigComment({
            "Слова, которых не должно быть в пароле, например название сервера. Короче 3 букв не учитываются.",
            "Пример:",
            "forbidden-words:",
            "  - myserver",
            "  - minecraft",
            "Пусто: []",
        })
        public List<String> FORBIDDEN_WORDS = List.of();

        @ConfigComment({
            "Проверка по базе утёкших паролей (Have I Been Pwned).",
            "Наружу уходят только 5 символов хеша, пароль сервер не покидает. Сайт недоступен — пароль пропускается.",
        })
        public Leaks LEAKS = new Leaks();
    }

    public static class Leaks {
        public static final String HIBP_URL = "https://api.pwnedpasswords.com/range/";

        public void normalize() {
            URL = URL == null || URL.isBlank() ? HIBP_URL : URL;
            FALLBACK_URL = FALLBACK_URL == null ? "" : FALLBACK_URL.trim();
            if (TIMEOUT == null || TIMEOUT.compareTo(Duration.ofMillis(500)) < 0) {
                TIMEOUT = Duration.ofMillis(500);
            }
            MIN_COUNT = Math.max(1, MIN_COUNT);
            CACHE_SIZE = Math.max(0, CACHE_SIZE);
        }

        @ConfigComment("Не давать поставить утёкший пароль.")
        public boolean CHECK_ON_REGISTER = true;

        @ConfigComment("При входе предупредить, если старый пароль утёк. Вход не запрещается.")
        public boolean WARN_ON_LOGIN = true;

        @ConfigComment("С какого числа утечек пароль запрещён. 1 — любой утёкший, 100000 — только самые частые.")
        public long MIN_COUNT = 1;

        @ConfigComment("Адрес проверки. Меняйте только на своё зеркало.")
        public String URL = "https://api.pwnedpasswords.com/range/";

        @ConfigComment({
            "Запасной адрес, если основной не ответил. Пусто — нет. По умолчанию сервис GWDG:",
            "он просит написать в его поддержку, прежде чем встраивать проверку.",
        })
        public String FALLBACK_URL = "https://pwcheck.gwdg.de/range/";

        @ConfigComment("Сколько ждать ответа.")
        public Duration TIMEOUT = Duration.ofSeconds(3);

        @ConfigComment("Сколько проверенных паролей помнить. 10000 ≈ 1 МБ.")
        public int CACHE_SIZE = 10_000;
    }

    public static class Attempts {
        @ConfigComment("Сколько неверных паролей подряд можно.")
        public int MAX = 5;

        @ConfigComment("На сколько после этого запретить ввод пароля.")
        public Duration LOCKOUT = Duration.ofSeconds(60);

        @ConfigComment("Ещё и не пускать с этого IP на время ip-ban-time.")
        public boolean IP_BAN = true;

        @ConfigComment("На сколько не пускать с этого IP, если ip-ban: true.")
        public Duration IP_BAN_TIME = Duration.ofSeconds(60);
    }

    public static class RejoinDelay {
        /** Целые секунды; пусто — не ждать. */
        public Duration delay(Duration value) {
            return value == null || value.isNegative() ? Duration.ZERO : Duration.ofSeconds(value.toSeconds());
        }

        @ConfigComment("Вышел, так и не войдя (кик по времени, выход с экрана входа). Мешает ботам перебирать пароли.")
        public Duration AFTER_FAILED_LOGIN = Duration.ofSeconds(5);

        @ConfigComment("Вышел после обычной игры. Защищает от дюпов через перезаход.")
        public Duration AFTER_PLAY = Duration.ZERO;
    }

    public static class Nickname {
        public boolean matches(String username) {
            return username != null && Pattern.compile(PATTERN).matcher(username).matches();
        }

        @ConfigComment("Какой ник можно: регулярное выражение.")
        public String PATTERN = "^[A-Za-z0-9_]{3,16}$";

        @ConfigComment("Не пускать с неподходящим ником сразу при входе. false — зайдёт, но не зарегистрируется.")
        public boolean CHECK_ON_JOIN = true;

        @ConfigComment({
            "Пускать только с ником в том же регистре, что при регистрации: Steve не войдёт как steve.",
            "Некоторые плагины считают их разными игроками и теряют данные.",
        })
        public boolean REQUIRE_ORIGINAL_CASE = true;
    }

    public static class AccountsPerIp {
        /** Не действуют ли на этот IP лимиты: точный адрес или подсеть из ignore-ips. */
        public boolean ignores(String ip) {
            return IpRanges.matches(IGNORE_IPS, ip);
        }

        public void check() {
            IGNORE_IPS = IGNORE_IPS == null ? List.of() : List.copyOf(IGNORE_IPS);
            ALERTS = ALERTS == null ? new Alerts() : ALERTS;
            ALERTS.FROM = Math.max(2, ALERTS.FROM);
            RECENT_DAYS = Math.max(0, RECENT_DAYS);
            if (MAX_ONLINE < 1 || MAX_REGISTERED < 1) {
                throw new IllegalArgumentException("папке protection → accounts-per-ip: max-online и max-registered должны быть больше 0");
            }
        }

        @ConfigComment("Сколько аккаунтов с одного IP одновременно в игре.")
        public int MAX_ONLINE = 10;

        @ConfigComment("Сколько аккаунтов можно зарегистрировать с одного IP.")
        public int MAX_REGISTERED = 10;

        @ConfigComment("Считать в max-registered только аккаунты, заходившие за столько дней. 0 — все.")
        public int RECENT_DAYS = 0;

        @ConfigComment({
            "IP и подсети (10.0.0.0/8) без этих лимитов.",
            "Пример:",
            "ignore-ips:",
            "  - 127.0.0.1",
            "  - 10.0.0.0/8",
            "Пусто: []",
        })
        public List<String> IGNORE_IPS = List.of("127.0.0.1");

        @ConfigComment("При отказе показать игроку его ники с этого IP, чтобы он вошёл в свой аккаунт.")
        public boolean SHOW_NAMES = true;

        @ConfigComment("Сообщать админам с правом pnauth.admin.alerts о мультиаккаунтах. Выключить себе: /pnauth alerts.")
        public Alerts ALERTS = new Alerts();
    }

    public static class Alerts {
        @ConfigComment("Присылать такие сообщения.")
        public boolean ENABLED = true;

        @ConfigComment("С какого числа аккаунтов на IP сообщать (не меньше 2).")
        public int FROM = 2;

        @ConfigComment("Сообщать о новом аккаунте с такого IP.")
        public boolean ON_REGISTER = true;

        @ConfigComment("Сообщать, что игрока не пустили по лимиту.")
        public boolean ON_REFUSED = true;
    }

    public static class Hashing {
        public HashAlgorithm algorithm() {
            if (ALGORITHM == null) {
                return HashAlgorithm.PBKDF2;
            }
            try {
                HashAlgorithm chosen = HashAlgorithm.valueOf(ALGORITHM.trim().toUpperCase(Locale.ROOT));
                if (!chosen.forNewPasswords()) {
                    throw new IllegalArgumentException(chosen + " только для перенесённых паролей");
                }
                return chosen;
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException("папке protection → hashing.algorithm: '" + ALGORITHM
                    + "'. Можно PBKDF2, BCRYPT или ARGON2.", exception);
            }
        }

        public void check() {
            ARGON2 = ARGON2 == null ? new Argon2() : ARGON2;
            algorithm();
            if (PBKDF2_ITERATIONS < 10_000) {
                throw new IllegalArgumentException("папке protection → hashing.pbkdf2-iterations слишком мал (от 10000)");
            }
            if (BCRYPT_COST < 4 || BCRYPT_COST > 31) {
                throw new IllegalArgumentException("папке protection → hashing.bcrypt-cost должен быть от 4 до 31");
            }
            if (BCRYPT_TARGET_MS != 0 && (BCRYPT_TARGET_MS < 50 || BCRYPT_TARGET_MS > 5000)) {
                throw new IllegalArgumentException("папке protection → hashing.bcrypt-target-ms: 0 или от 50 до 5000");
            }
            if (ARGON2.ITERATIONS < 1 || ARGON2.MEMORY_KB < 8 || ARGON2.PARALLELISM < 1) {
                throw new IllegalArgumentException("папке protection → hashing.argon2: неверные значения");
            }
        }

        @ConfigComment("PBKDF2 (по умолчанию, совместим со всем), BCRYPT или ARGON2.")
        public String ALGORITHM = "PBKDF2";

        @ConfigComment("PBKDF2: число повторов. Чем больше, тем медленнее перебор и вход.")
        public int PBKDF2_ITERATIONS = 600_000;

        @ConfigComment("Чем больше, тем медленнее перебор и вход.")
        public int BCRYPT_COST = 12;

        @ConfigComment({
            "BCRYPT: подобрать стоимость под это железо. За сколько миллисекунд должен считаться один хеш, 50–5000.",
            "0 — не подбирать, брать bcrypt-cost. Замер идёт при запуске и пишется в лог; выбранная стоимость",
            "лежит между 10 и 20, а у старых хешей другой стоимости пароль пересчитается при следующем входе.",
        })
        public int BCRYPT_TARGET_MS = 0;

        @ConfigComment("Настройки ARGON2.")
        public Argon2 ARGON2 = new Argon2();

        @ConfigComment({
            "Сколько паролей проверяется одновременно, остальные ждут в очереди (игрок видит «Проверяем пароль»).",
            "0 — половина ядер. С ARGON2 память = это число × memory-kb.",
        })
        public int MAX_PARALLEL = 0;
    }

    public static class Argon2 {
        @ConfigComment("Число проходов по памяти.")
        public int ITERATIONS = 2;

        @ConfigComment("Память на одну проверку, КБ.")
        public int MEMORY_KB = 65_536;

        @ConfigComment("Потоков на одну проверку.")
        public int PARALLELISM = 1;
    }
}
