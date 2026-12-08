package ru.privatenull.pnauth.verification.bot;

/** Мелочи для сообщений об ошибках ботов. */
final class BotErrors {
    private BotErrors() {
    }

    /** Самая глубокая причина с текстом: так в логе видно суть, а не обёртки. */
    static String cause(Throwable error) {
        Throwable root = error;
        while (root.getCause() != null && root != root.getCause()) {
            root = root.getCause();
        }
        return root.getMessage() != null ? root.getMessage() : root.getClass().getSimpleName();
    }
}
