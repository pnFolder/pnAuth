package ru.privatenull.pnauth.libs;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Тяжёлые библиотеки, которых нет в jar: pnLibrary скачивает их из Maven Central при первом обращении и запоминает.
 * Так сам jar маленький, а драйвер MySQL качается только тому, кто выбрал MySQL. Код вызывает {@link #ensure(Lib)}
 * перед первым использованием; без загрузчика (тесты, Hub, где всё внутри jar) вызов ничего не делает.
 */
public final class Libraries {
    /** Что умеет загрузчик: скачать и подключить библиотеку по {@code группа:артефакт:версия}. */
    @FunctionalInterface
    public interface Loader {
        void load(String coordinates);
    }

    /** Библиотека и все её jar: pnLibrary не разбирает транзитивные зависимости, поэтому перечислены они все. */
    public enum Lib {
        SQLITE("SQLite", "org.xerial:sqlite-jdbc:3.46.1.3"),
        MYSQL("MySQL", "com.mysql:mysql-connector-j:8.4.0"),
        MARIADB("MariaDB", "org.mariadb.jdbc:mariadb-java-client:3.4.1"),
        H2("H2", "com.h2database:h2:2.3.232"),
        POSTGRESQL("PostgreSQL", "org.postgresql:postgresql:42.7.7"),
        MONGODB("MongoDB", "org.mongodb:mongodb-driver-sync:5.2.1", "org.mongodb:mongodb-driver-core:5.2.1",
            "org.mongodb:bson:5.2.1", "org.mongodb:bson-record-codec:5.2.1"),
        /** Мост к PicoLimbo и к Argon2. */
        JNA("JNA", "net.java.dev.jna:jna:5.16.0"),
        /** Argon2 с готовыми библиотеками под все системы. */
        ARGON2("Argon2", "de.mkammerer:argon2-jvm:2.12", "de.mkammerer:argon2-jvm-nolibs:2.12"),
        /** Дайджесты MD2, MD4, Tiger, BLAKE2b, Whirlpool для паролей, перенесённых из других плагинов. */
        BOUNCYCASTLE("BouncyCastle", "org.bouncycastle:bcprov-jdk18on:1.78.1"),
        /** JSON и TOML: сообщения, мосты Telegram/Discord/VK, Hub, конфиги PicoLimbo. */
        JACKSON("Jackson", "com.fasterxml.jackson.core:jackson-core:2.17.2",
            "com.fasterxml.jackson.core:jackson-annotations:2.17.2",
            "com.fasterxml.jackson.core:jackson-databind:2.17.2",
            "com.fasterxml.jackson.dataformat:jackson-dataformat-toml:2.17.2");

        private final String title;
        private final List<String> coordinates;

        Lib(String title, String... coordinates) {
            this.title = title;
            this.coordinates = List.of(coordinates);
        }

        public String title() {
            return title;
        }

        public List<String> coordinates() {
            return coordinates;
        }
    }

    private static final Set<Lib> LOADED = EnumSet.noneOf(Lib.class);
    private static volatile Loader loader;

    private Libraries() {
    }

    /** Подключает загрузчик (pnLibrary); {@code null} отключает. */
    public static synchronized void use(Loader value) {
        loader = value;
        LOADED.clear();
    }

    /** Библиотека для адреса {@code jdbc:...}; пусто для неизвестной базы. */
    public static Optional<Lib> forJdbcUrl(String url) {
        String lower = url == null ? "" : url.toLowerCase(Locale.ROOT);
        if (lower.startsWith("jdbc:sqlite:")) {
            return Optional.of(Lib.SQLITE);
        } else if (lower.startsWith("jdbc:mysql:")) {
            return Optional.of(Lib.MYSQL);
        } else if (lower.startsWith("jdbc:mariadb:")) {
            return Optional.of(Lib.MARIADB);
        } else if (lower.startsWith("jdbc:h2:")) {
            return Optional.of(Lib.H2);
        } else if (lower.startsWith("jdbc:postgresql:")) {
            return Optional.of(Lib.POSTGRESQL);
        }
        return Optional.empty();
    }

    /** Загружает драйвер для адреса базы, если он нужен и ещё не загружен. */
    public static void ensureJdbc(String url) {
        forJdbcUrl(url).ifPresent(Libraries::ensure);
    }

    /**
     * Скачивает и подключает библиотеку, если ещё не сделано.
     *
     * @throws IllegalStateException не удалось скачать: нет сети или Maven Central недоступен
     */
    public static synchronized void ensure(Lib lib) {
        ensure(lib, coordinates -> {
        });
    }

    static synchronized boolean pending(Lib lib) {
        return loader != null && !LOADED.contains(lib);
    }

    /** То же, но сообщает о каждом готовом jar: по нему считается прогресс на старте. */
    static synchronized void ensure(Lib lib, Consumer<String> ready) {
        Loader current = loader;
        if (current == null || LOADED.contains(lib)) {
            return;
        }
        try {
            for (String coordinates : lib.coordinates()) {
                current.load(coordinates);
                ready.accept(coordinates);
            }
        } catch (RuntimeException failure) {
            throw new IllegalStateException("Не удалось загрузить библиотеку " + lib.title() + " ("
                + String.join(", ", lib.coordinates()) + "): " + failure.getMessage()
                + ". Проверьте доступ в интернет или положите jar в plugins/pnLibrary.", failure);
        }
        LOADED.add(lib);
    }
}
