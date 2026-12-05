package ru.privatenull.pnauth.flow;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import ru.privatenull.pnauth.config.Config;

/** Первые надписи на сервере входа: сразу или после задержки из настроек. */
public final class FirstShow {
    private FirstShow() {
    }

    public static void run(Runnable show) {
        Duration delay = Config.MAIN.INTERFACE.FIRST_SHOW_DELAY;
        if (delay == null || delay.isZero() || delay.isNegative()) {
            show.run();
        } else {
            CompletableFuture.delayedExecutor(delay.toMillis(), TimeUnit.MILLISECONDS).execute(show);
        }
    }
}
