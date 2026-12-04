package ru.privatenull.pnauth.config.files;

import org.pnfolder.pnlibrary.api.config.ConfigComment;

import java.time.Duration;
import java.util.List;

/** Файл {@code security.yml}: пароль, попытки входа, ник, аккаунты на IP, хеширование. */
@ConfigComment({
    "pnAuth: защита — пароль, попытки входа, ник, аккаунты на один IP, хеширование.",
    "Связано: выгонять ли за блокировку — config.yml → login.kick; блокировки 2FA — login-methods.yml → totp.",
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

    public static class Password {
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

        @ConfigComment("Слова, которых не должно быть в пароле, например название сервера. Короче 3 букв не учитываются.")
        public List<String> FORBIDDEN_WORDS = List.of();

        @ConfigComment({
            "Проверка по базе утёкших паролей (Have I Been Pwned).",
            "Наружу уходят только 5 символов хеша, пароль сервер не покидает. Сайт недоступен — пароль пропускается.",
        })
        public Leaks LEAKS = new Leaks();
    }

    public static class Leaks {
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
        @ConfigComment("Вышел, так и не войдя (кик по времени, выход с экрана входа). Мешает ботам перебирать пароли.")
        public Duration AFTER_FAILED_LOGIN = Duration.ofSeconds(5);

        @ConfigComment("Вышел после обычной игры. Защищает от дюпов через перезаход.")
        public Duration AFTER_PLAY = Duration.ZERO;
    }

    public static class Nickname {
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
        @ConfigComment("Сколько аккаунтов с одного IP одновременно в игре.")
        public int MAX_ONLINE = 10;

        @ConfigComment("Сколько аккаунтов можно зарегистрировать с одного IP.")
        public int MAX_REGISTERED = 10;

        @ConfigComment("Считать в max-registered только аккаунты, заходившие за столько дней. 0 — все.")
        public int RECENT_DAYS = 0;

        @ConfigComment("IP и подсети (10.0.0.0/8) без этих лимитов.")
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
        @ConfigComment("PBKDF2 (по умолчанию, совместим со всем), BCRYPT или ARGON2.")
        public String ALGORITHM = "PBKDF2";

        @ConfigComment("PBKDF2: число повторов. Чем больше, тем медленнее перебор и вход.")
        public int PBKDF2_ITERATIONS = 600_000;

        @ConfigComment("Чем больше, тем медленнее перебор и вход.")
        public int BCRYPT_COST = 12;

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
