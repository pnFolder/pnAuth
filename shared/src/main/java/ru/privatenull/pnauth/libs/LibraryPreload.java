package ru.privatenull.pnauth.libs;

import ru.privatenull.pnauth.security.password.HashAlgorithm;
import ru.privatenull.pnauth.security.password.LegacyChainStep;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Качает на старте то, что иначе скачивалось бы во время входа игрока: Argon2 и BouncyCastle. Что нужно,
 * видно по настроенному алгоритму и по хешам в базе. Драйвер базы и Jackson грузятся на старте и так.
 */
public final class LibraryPreload {
    private static final Set<LegacyChainStep> BOUNCYCASTLE_STEPS = EnumSet.of(
            LegacyChainStep.MD2, LegacyChainStep.MD4, LegacyChainStep.TIGER, LegacyChainStep.BLAKE2B_160,
            LegacyChainStep.BLAKE2B_256, LegacyChainStep.BLAKE2B_384, LegacyChainStep.BLAKE2B_512,
            LegacyChainStep.WHIRLPOOL);

    private final Consumer<String> info;
    private final Consumer<String> warning;
    private final List<String> driver = new ArrayList<>();
    private volatile int done;
    private volatile int total;

    public LibraryPreload(Consumer<String> info, Consumer<String> warning) {
        this.info = info;
        this.warning = warning;
    }

    /** Драйвер базы нужен раньше остального: без него не прочитать, какие пароли в ней лежат. */
    public void driver(String jdbcUrl) {
        Libraries.forJdbcUrl(jdbcUrl).filter(Libraries::pending)
                .ifPresent(lib -> {
                    try (DownloadProgress.Watch ignored = watch(() -> "качаю драйвер базы")) {
                        load(lib, driver::add);
                    }
                });
    }

    /** Качает остальное. Молчит, если всё нашлось быстро; долгую загрузку показывает «готово k из N». */
    public void rest(Set<Libraries.Lib> required) {
        List<Libraries.Lib> pending = required.stream().filter(Libraries::pending).toList();
        total = driver.size() + pending.stream().mapToInt(lib -> lib.coordinates().size()).sum();
        done = driver.size();
        try (DownloadProgress.Watch ignored = watch(() -> "готово " + done + " из " + total)) {
            pending.forEach(lib -> load(lib, coordinates -> done++));
        }
    }

    private DownloadProgress.Watch watch(Supplier<String> status) {
        return DownloadProgress.watch("Библиотеки", status, info);
    }

    /** Ошибка не останавливает запуск: библиотека ещё раз запросится при первом обращении. */
    private void load(Libraries.Lib lib, Consumer<String> ready) {
        try {
            Libraries.ensure(lib, ready);
        } catch (IllegalStateException failure) {
            warning.accept(failure.getMessage());
        }
    }

    /**
     * @param configured алгоритм новых паролей
     * @param stored     алгоритмы, которые уже есть в базе
     * @param chains     строки цепочек ({@code шаги;хеш}) из базы
     */
    public static Set<Libraries.Lib> required(HashAlgorithm configured, Collection<HashAlgorithm> stored,
                                              Collection<String> chains) {
        Set<Libraries.Lib> required = EnumSet.noneOf(Libraries.Lib.class);
        if (configured == HashAlgorithm.ARGON2 || stored.contains(HashAlgorithm.ARGON2)) {
            required.add(Libraries.Lib.JNA);
            required.add(Libraries.Lib.ARGON2);
        }
        if (chains.stream().anyMatch(LibraryPreload::needsBouncyCastle)) {
            required.add(Libraries.Lib.BOUNCYCASTLE);
        }
        return required;
    }

    private static boolean needsBouncyCastle(String chain) {
        int split = chain == null ? -1 : chain.indexOf(';');
        if (split <= 0) {
            return false;
        }
        LegacyChainStep[] values = LegacyChainStep.values();
        for (String ordinal : chain.substring(0, split).split(",")) {
            try {
                if (BOUNCYCASTLE_STEPS.contains(values[Integer.parseInt(ordinal.trim())])) {
                    return true;
                }
            } catch (NumberFormatException | ArrayIndexOutOfBoundsException broken) {
                return false;
            }
        }
        return false;
    }
}
