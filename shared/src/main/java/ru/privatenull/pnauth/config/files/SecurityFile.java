package ru.privatenull.pnauth.config.files;

import org.pnfolder.pnlibrary.api.config.ConfigComment;

import java.time.Duration;
import java.util.List;

/** Файл {@code security.yml}: пароль, попытки входа, ник, аккаунты на IP, хеширование. */
@ConfigComment("pnAuth: защита — пароль, попытки входа, ник, аккаунты на один IP, хеширование.")
public class SecurityFile {
    @ConfigComment("Какой пароль можно поставить.")
    public Password password = new Password();

    @ConfigComment("Неверный пароль: сколько попыток и что потом.")
    public Attempts attempts = new Attempts();

    @ConfigComment("Сколько ждать, прежде чем снова зайти тем же ником. 0s — не ждать.")
    public RejoinDelay rejoinDelay = new RejoinDelay();

    @ConfigComment("Какой ник можно.")
    public Nickname nickname = new Nickname();

    @ConfigComment("Сколько аккаунтов можно с одного IP.")
    public AccountsPerIp accountsPerIp = new AccountsPerIp();

    @ConfigComment("Как хранятся пароли. Меняйте, только если знаете зачем.")
    public Hashing hashing = new Hashing();

    public static class Password {
        @ConfigComment("Длина от и до, включительно.")
        public int minLength = 8;

        public int maxLength = 64;

        @ConfigComment("При регистрации ввести пароль дважды.")
        public boolean repeatOnRegister = true;

        @ConfigComment("Запретить пароль с ником игрока (и ником задом наперёд).")
        public boolean forbidUsername = true;

        @ConfigComment("Запретить частые пароли (qwerty123, password) и вида aaaaaaaa, 12345678.")
        public boolean forbidCommon = true;

        @ConfigComment("Запретить пароль только из цифр, например 20081999.")
        public boolean forbidOnlyDigits = false;

        @ConfigComment("Сколько цифр нужно минимум. 0 — не требовать.")
        public int minDigits = 0;

        @ConfigComment("Сколько букв нужно минимум. 0 — не требовать.")
        public int minLetters = 0;

        @ConfigComment("Слова, которых не должно быть в пароле, например название сервера. Короче 3 букв не учитываются.")
        public List<String> forbiddenWords = List.of();

        @ConfigComment({
            "Проверка по базе утёкших паролей (Have I Been Pwned).",
            "Наружу уходят только 5 символов хеша, пароль сервер не покидает. Сайт недоступен — пароль пропускается.",
        })
        public Leaks leaks = new Leaks();
    }

    public static class Leaks {
        @ConfigComment("Не давать поставить утёкший пароль.")
        public boolean checkOnRegister = true;

        @ConfigComment("При входе предупредить, если старый пароль утёк. Вход не запрещается.")
        public boolean warnOnLogin = true;

        @ConfigComment("С какого числа утечек пароль запрещён. 1 — любой утёкший, 100000 — только самые частые.")
        public long minCount = 1;

        @ConfigComment("Адрес проверки. Меняйте только на своё зеркало.")
        public String url = "https://api.pwnedpasswords.com/range/";

        @ConfigComment({
            "Запасной адрес, если основной не ответил. Пусто — нет. По умолчанию сервис GWDG:",
            "он просит написать в его поддержку, прежде чем встраивать проверку.",
        })
        public String fallbackUrl = "https://pwcheck.gwdg.de/range/";

        @ConfigComment("Сколько ждать ответа.")
        public Duration timeout = Duration.ofSeconds(3);

        @ConfigComment("Сколько проверенных паролей помнить. 10000 ≈ 1 МБ.")
        public int cacheSize = 10_000;
    }

    public static class Attempts {
        @ConfigComment("Сколько неверных паролей подряд можно.")
        public int max = 5;

        @ConfigComment("На сколько после этого запретить ввод пароля.")
        public Duration lockout = Duration.ofSeconds(60);

        @ConfigComment("Ещё и не пускать с этого IP на время ip-ban-time.")
        public boolean ipBan = true;

        public Duration ipBanTime = Duration.ofSeconds(60);
    }

    public static class RejoinDelay {
        @ConfigComment("Вышел, так и не войдя (кик по времени, выход с экрана входа). Мешает ботам перебирать пароли.")
        public Duration afterFailedLogin = Duration.ofSeconds(5);

        @ConfigComment("Вышел после обычной игры. Защищает от дюпов через перезаход.")
        public Duration afterPlay = Duration.ZERO;
    }

    public static class Nickname {
        @ConfigComment("Какой ник можно: регулярное выражение.")
        public String pattern = "^[A-Za-z0-9_]{3,16}$";

        @ConfigComment("Не пускать с неподходящим ником сразу при входе. false — зайдёт, но не зарегистрируется.")
        public boolean checkOnJoin = true;

        @ConfigComment({
            "Пускать только с ником в том же регистре, что при регистрации: Steve не войдёт как steve.",
            "Некоторые плагины считают их разными игроками и теряют данные.",
        })
        public boolean requireOriginalCase = true;
    }

    public static class AccountsPerIp {
        @ConfigComment("Сколько аккаунтов с одного IP одновременно в игре.")
        public int maxOnline = 10;

        @ConfigComment("Сколько аккаунтов можно зарегистрировать с одного IP.")
        public int maxRegistered = 10;

        @ConfigComment("Считать в max-registered только аккаунты, заходившие за столько дней. 0 — все.")
        public int recentDays = 0;

        @ConfigComment("IP и подсети (10.0.0.0/8) без этих лимитов.")
        public List<String> ignoreIps = List.of("127.0.0.1");

        @ConfigComment("При отказе показать игроку его ники с этого IP, чтобы он вошёл в свой аккаунт.")
        public boolean showNames = true;

        @ConfigComment("Сообщать админам с правом pnauth.admin.alerts о мультиаккаунтах. Выключить себе: /pnauth alerts.")
        public Alerts alerts = new Alerts();
    }

    public static class Alerts {
        public boolean enabled = true;

        @ConfigComment("С какого числа аккаунтов на IP сообщать (не меньше 2).")
        public int from = 2;

        @ConfigComment("Сообщать о новом аккаунте с такого IP.")
        public boolean onRegister = true;

        @ConfigComment("Сообщать, что игрока не пустили по лимиту.")
        public boolean onRefused = true;
    }

    public static class Hashing {
        @ConfigComment("PBKDF2 (по умолчанию, совместим со всем), BCRYPT или ARGON2.")
        public String algorithm = "PBKDF2";

        public int pbkdf2Iterations = 600_000;

        @ConfigComment("Чем больше, тем медленнее перебор и вход.")
        public int bcryptCost = 12;

        public Argon2 argon2 = new Argon2();

        @ConfigComment({
            "Сколько паролей проверяется одновременно, остальные ждут в очереди (игрок видит «Проверяем пароль»).",
            "0 — половина ядер. С ARGON2 память = это число × memory-kb.",
        })
        public int maxParallel = 0;
    }

    public static class Argon2 {
        public int iterations = 2;

        @ConfigComment("Память на одну проверку, КБ.")
        public int memoryKb = 65_536;

        public int parallelism = 1;
    }
}
