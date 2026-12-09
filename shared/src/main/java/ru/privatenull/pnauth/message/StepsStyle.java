package ru.privatenull.pnauth.message;

import java.time.Duration;

/**
 * Всё, что настраивается у входа этапами: {@code config.yml → interface.steps}.
 *
 * @param figure      правило выбора фигуры, см. {@link Figures}
 * @param chatGap     пустые строки перед карточкой
 * @param repeatEvery как часто присылать карточку заново; ноль — не присылать
 * @param afterError  через сколько после ошибки вернуть обычную карточку
 * @param hurryAt     с какого остатка времени торопить
 */
public record StepsStyle(
    boolean enabled,
    String figure,
    int chatGap,
    Duration repeatEvery,
    Duration afterError,
    Duration hurryAt,
    Bar bossBar,
    boolean screenTitle,
    Waiting waiting
) {
    /** Ожидание подтверждения в мессенджере: {@code config.yml → interface.waiting}. */
    public record Waiting(boolean enabled, boolean bossBar, String color, String overlay, boolean title, boolean chat,
                          Duration repeatEvery, boolean showHint, boolean showTime) {
        public static final Waiting DEFAULT = new Waiting(true, true, "PURPLE", "PROGRESS", true, true,
            Duration.ofSeconds(8), true, true);

        public Waiting {
            repeatEvery = repeatEvery == null || repeatEvery.isNegative() ? Duration.ZERO : repeatEvery;
        }
    }

    /**
     * Полоса сверху: {@code config.yml → interface.steps.bossbar}. Надписи — {@code steps.bar.*} в texts/login.yml.
     *
     * @param fill        true — полоса растёт по мере того, как идёт время, false — убывает
     * @param style       compact — задание и таймер, classic — дорожка этапов
     * @param rotateEvery как часто сменять подсказку; ноль — не сменять
     */
    public record Bar(boolean enabled, String color, String overlay, boolean dynamicColor, boolean fill,
                      String errorColor, String style, Duration rotateEvery) {
        public static final Bar DEFAULT = new Bar(true, "BLUE", "PROGRESS", true, true, "RED",
            "compact", Duration.ofSeconds(3));

        public Bar {
            style = "classic".equalsIgnoreCase(style == null ? "" : style.trim()) ? "classic" : "compact";
            rotateEvery = rotateEvery == null || rotateEvery.isNegative() ? Duration.ZERO : rotateEvery;
        }

        public boolean compact() { return "compact".equals(style); }
    }

    /** По умолчанию в коде: без отступа, чтобы карточка была ровно в свои десять строк. */
    public static final StepsStyle DEFAULT = new StepsStyle(true, "random", 0, Duration.ofSeconds(8),
        Duration.ofSeconds(3), Duration.ofSeconds(15), Bar.DEFAULT, true, Waiting.DEFAULT);

    public StepsStyle {
        figure = figure == null || figure.isBlank() ? "random" : figure;
        chatGap = Math.max(0, Math.min(100, chatGap));
        repeatEvery = repeatEvery == null ? Duration.ZERO : repeatEvery;
        afterError = afterError == null ? Duration.ZERO : afterError;
        hurryAt = hurryAt == null ? Duration.ZERO : hurryAt;
        bossBar = bossBar == null ? Bar.DEFAULT : bossBar;
        waiting = waiting == null ? Waiting.DEFAULT : waiting;
    }

    /** Тот же вход с другим видом боссбара: {@code compact} или {@code classic}. */
    public StepsStyle withBarStyle(String style) {
        Bar bar = new Bar(bossBar.enabled(), bossBar.color(), bossBar.overlay(), bossBar.dynamicColor(), bossBar.fill(),
            bossBar.errorColor(), style, bossBar.rotateEvery());
        return new StepsStyle(enabled, figure, chatGap, repeatEvery, afterError, hurryAt, bar, screenTitle, waiting);
    }

    public StepsStyle withWaiting(Waiting value) {
        return new StepsStyle(enabled, figure, chatGap, repeatEvery, afterError, hurryAt, bossBar, screenTitle, value);
    }

    public StepsStyle withEnabled(boolean value) {
        return new StepsStyle(value, figure, chatGap, repeatEvery, afterError, hurryAt, bossBar, screenTitle, waiting);
    }

    public StepsStyle withChatGap(int lines) {
        return new StepsStyle(enabled, figure, lines, repeatEvery, afterError, hurryAt, bossBar, screenTitle, waiting);
    }

    public StepsStyle withTiming(Duration repeat, Duration error) {
        return new StepsStyle(enabled, figure, chatGap, repeat, error, hurryAt, bossBar, screenTitle, waiting);
    }
}
