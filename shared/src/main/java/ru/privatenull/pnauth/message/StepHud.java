package ru.privatenull.pnauth.message;

import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.config.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Боссбар и крупная надпись этапов входа: дорожка (classic) или задание с таймером (compact). */
final class StepHud {
    private final LoginSteps owner;
    private final AuthMessages messages;
    /** С какой секунды крутятся подсказки этапа: {номер этапа, секунда}. Новый этап начинает с названия. */
    private final Map<UUID, long[]> rotations = new ConcurrentHashMap<>();

    StepHud(LoginSteps owner, AuthMessages messages) {
        this.owner = owner;
        this.messages = messages;
    }

    void forget(UUID playerId) { rotations.remove(playerId); }

    /**
     * Надпись боссбара: {@code steps.bar.text} — любой свой текст. {steps} и {time} собираются из
     * {@code steps.bar.parts}, но пользоваться ими не обязательно.
     */
    String bar(AuthStatus status, String player, UUID playerId, String clock) {
        List<LoginStage> steps = owner.steps(status, playerId);
        int current = owner.position(status, playerId);
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < steps.size(); i++) {
            if (i > 0) {
                line.append(owner.template(Config.TEXTS.LOGIN.STEPS.BAR.PARTS.SEPARATOR));
            }
            LoginSteps.State state = i < current ? LoginSteps.State.DONE : i == current ? LoginSteps.State.CURRENT : LoginSteps.State.LATER;
            line.append(owner.template(LoginSteps.barPart(state),
                "step", messages.text(steps.get(i).shortName()),
                "number", Integer.toString(i + 1)));
        }
        boolean compact = owner.style().bossBar().compact();
        String seconds = Long.toString(seconds(clock));
        String time = compact
            ? owner.template(owner.hurry(playerId) ? Config.TEXTS.LOGIN.STEPS.BAR.COMPACT_HURRY : Config.TEXTS.LOGIN.STEPS.BAR.COMPACT_TIME,
                "seconds", seconds, "time", clock)
            : owner.template(owner.hurry(playerId) ? Config.TEXTS.LOGIN.STEPS.BAR.PARTS.TIME_HURRY : Config.TEXTS.LOGIN.STEPS.BAR.PARTS.TIME, "time", clock);
        LoginSteps.Trouble trouble = owner.trouble(playerId);
        if (trouble != null) {
            return owner.template(owner.style().bossBar().compact()
                    ? Config.TEXTS.LOGIN.STEPS.BAR.COMPACT_ERROR : Config.TEXTS.LOGIN.STEPS.BAR.ERROR,
                "error", messages.text(trouble.problem().text(), trouble.values()),
                "advice", messages.text(trouble.problem().advice(), trouble.values()),
                "time", time, "clock", clock, "player", player);
        }
        LoginStage stage = steps.get(current);
        Map<String, String> values = messages.valuesFor(status, player);
        if (compact) {
            List<String> phrases = phrases(stage, values, messages.passwordInChat());
            return owner.template(Config.TEXTS.LOGIN.STEPS.BAR.COMPACT,
                "task", phrases.get(turn(playerId, current, seconds(clock), phrases.size())),
                "time", time, "clock", clock, "seconds", seconds, "player", player);
        }
        return owner.template(Config.TEXTS.LOGIN.STEPS.BAR.TEXT,
            "steps", line.toString(),
            "step", messages.text(stage.title(), values),
            "hint", owner.hint(stage, values, messages.passwordInChat()),
            "time", time, "clock", clock,
            "number", Integer.toString(current + 1),
            "total", Integer.toString(steps.size()),
            "player", player);
    }

    /** Крупная надпись: {@code [0]} — крупно, {@code [1]} — мелко. {@code null}, если экран сейчас не наш. */
    String[] title(AuthStatus status, String player, UUID playerId) {
        if (!owner.onScreen(playerId) || !owner.style().screenTitle() || !LoginSteps.staged(status)) {
            return null;
        }
        LoginSteps.Trouble trouble = owner.trouble(playerId);
        if (trouble != null) {
            String error = messages.text(trouble.problem().text(), trouble.values());
            String advice = messages.text(trouble.problem().advice(), trouble.values());
            if (owner.style().bossBar().compact()) {
                String stage = messages.text(owner.steps(status, playerId).get(owner.position(status, playerId)).shortName());
                return new String[] {
                    owner.template(Config.TEXTS.LOGIN.STEPS.SCREEN.SHORT_ERROR_TITLE, "short", stage, "error", error),
                    owner.template(Config.TEXTS.LOGIN.STEPS.SCREEN.SHORT_ERROR_SUBTITLE, "short", stage, "error", error)
                };
            }
            return new String[] {
                owner.template(Config.TEXTS.LOGIN.STEPS.SCREEN.ERROR_TITLE, "error", error, "advice", advice),
                owner.template(Config.TEXTS.LOGIN.STEPS.SCREEN.ERROR_SUBTITLE, "error", error, "advice", advice)
            };
        }
        int position = owner.position(status, playerId);
        LoginStage step = owner.steps(status, playerId).get(position);
        Map<String, String> values = messages.valuesFor(status, player);
        String name = messages.text(step.title(), values);
        String hint = owner.hint(step, values, messages.passwordInChat());
        if (owner.style().bossBar().compact()) {
            // Крупно — что сделать, а мелкая строка по очереди показывает все способы.
            List<String> ways = phrases(step, values, messages.passwordInChat());
            ways.remove(0);
            if (!ways.isEmpty()) {
                hint = ways.get(turn(playerId, position, owner.remaining(playerId), ways.size()));
            }
            String word = messages.text(step.shortName());
            return new String[] {
                owner.template(Config.TEXTS.LOGIN.STEPS.SCREEN.SHORT_TITLE, "short", word, "hint", hint),
                owner.template(Config.TEXTS.LOGIN.STEPS.SCREEN.SHORT_SUBTITLE, "short", word, "hint", hint)
            };
        }
        return new String[] {
            owner.template(Config.TEXTS.LOGIN.STEPS.SCREEN.TITLE, "step", name, "hint", hint),
            owner.template(Config.TEXTS.LOGIN.STEPS.SCREEN.SUBTITLE, "step", name, "hint", hint)
        };
    }

    /** Что по очереди пишется на этапе: название, подсказка и, если вводить можно двумя способами, команда. */
    private List<String> phrases(LoginStage step, Map<String, String> values, boolean passwordInChat) {
        List<String> phrases = new ArrayList<>();
        phrases.add(messages.text(step.title(), values));
        String hint = owner.hint(step, values, passwordInChat);
        if (!hint.isBlank()) {
            phrases.add(capital(hint));
        }
        String command = messages.text(step.hintCommand(), values);
        if (passwordInChat && command.contains("/") && !command.equals(hint)) {
            phrases.add(capital(owner.template(Config.TEXTS.LOGIN.STEPS.BAR.COMPACT_OR, "hint", command)));
        }
        return phrases;
    }

    private int turn(UUID playerId, int stage, long seconds, int size) {
        long every = owner.style().bossBar().rotateEvery().toSeconds();
        if (every <= 0L || size < 2) {
            return 0;
        }
        long[] from = rotations.compute(playerId, (id, old) ->
            old == null || old[0] != stage || old[1] < seconds ? new long[] {stage, seconds} : old);
        return (int) ((from[1] - seconds) / every % size);
    }

    /** Заглавная первая буква, не трогая теги перед ней. Команды ({@code /login}) остаются как есть. */
    private static String capital(String text) {
        int at = 0;
        while (at < text.length() && text.charAt(at) == '<' && text.indexOf('>', at) > at) {
            at = text.indexOf('>', at) + 1;
        }
        return at >= text.length() ? text
            : text.substring(0, at) + Character.toUpperCase(text.charAt(at)) + text.substring(at + 1);
    }

    private static long seconds(String clock) {
        long total = 0L;
        for (String part : clock.split(":")) {
            total = total * 60L + Long.parseLong(part.trim());
        }
        return total;
    }

    /** Для {@code /pnauth bar}: вид полосы и всё, что на ней по очереди появится. */
    List<String> preview() {
        StepsStyle.Bar bar = owner.style().bossBar();
        List<String> lines = new ArrayList<>();
        lines.add("<color:#FFB347><bold>Боссбар входа:</bold></color> <white>" + bar.style()
            + "</white> <color:#69747E>(login/screen.yml → interface.steps.bossbar.style: compact | classic)</color>");
        for (AuthStatus status : List.of(AuthStatus.UNREGISTERED, AuthStatus.UNAUTHENTICATED)) {
            Map<String, String> values = messages.valuesFor(status, "");
            for (LoginStage stage : owner.steps(status)) {
                if (!LoginSteps.staged(status)) {
                    continue;
                }
                lines.add(" <color:#69747E>•</color> " + String.join(" <color:#69747E>→</color> ",
                    phrases(stage, values, messages.passwordInChat())));
            }
        }
        return lines;
    }
}
