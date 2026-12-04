package ru.privatenull.pnauth.message;

import org.pnfolder.pnlibrary.api.config.ConfigLines;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.config.AuthMessagesYamlConfig;
import ru.privatenull.pnauth.display.Screen;
import ru.privatenull.pnauth.message.render.MessageRenderer;
import ru.privatenull.pnauth.message.render.MessageRenderers;

import org.pnfolder.pnlibrary.api.scenario.actions.Action;
import org.pnfolder.pnlibrary.api.scenario.actions.builtin.ActionTextForm;
import org.pnfolder.pnlibrary.api.scenario.actions.builtin.MessageAction;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class AuthMessages {
    private final Map<String, Object> values;
    private final MessageFormat format;
    private final MessageRenderer renderer;

    private AuthMessages(Map<String, Object> values, MessageFormat format) {
        this.values = Map.copyOf(values);
        this.format = format;
        this.renderer = MessageRenderers.forFormat(format);
    }

    /** Кто выполняет действия из текстов: игрок, список действий, значения для {имён}. */
    @FunctionalInterface
    public interface EffectRunner {
        void run(UUID playerId, List<Action> actions, Map<String, String> values);
    }

    private volatile EffectRunner effectRunner;

    public void effectRunner(EffectRunner runner) {
        this.effectRunner = runner;
    }

    /** Выполняет действия сообщения {@code key} (звук, титул, команда). Сам текст отправляет вызывающий. */
    public void play(UUID playerId, String key, Map<String, String> values) {
        EffectRunner runner = effectRunner;
        List<Action> effects = playerId == null || runner == null ? List.of() : effects(key);
        if (!effects.isEmpty()) {
            runner.run(playerId, effects, values);
        }
    }

    /** Действия сообщения: строки с меткой, кроме обычного текста. */
    public List<Action> effects(String key) {
        Object value = resolve(key);
        if (value == null) {
            return List.of();
        }
        List<Action> result = new ArrayList<>();
        for (String line : ConfigLines.from(value).joined().split("\n")) {
            if (line.startsWith("[ghast]")) {
                continue;
            }
            Action action = ActionTextForm.parse(line);
            if (!(action instanceof MessageAction)) {
                result.add(action);
            }
        }
        return result;
    }

    /**
     * С каким гастом показать карточку; {@code null} — без него. В тексте из действий гаст есть только там, где
     * есть строка {@code [ghast] настроение}; текст без меток рисуется как раньше.
     */
    private GhastCard.Mood ghastMood(String key, GhastCard.Mood usual) {
        Object value = resolve(key);
        if (value == null) {
            return usual;
        }
        boolean tagged = false;
        for (String line : ConfigLines.from(value).joined().split("\n")) {
            if (line.startsWith("[ghast]")) {
                String name = line.substring("[ghast]".length()).trim().toUpperCase(Locale.ROOT);
                if (name.equals("OFF")) {
                    return null;
                }
                for (GhastCard.Mood mood : GhastCard.Mood.values()) {
                    if (mood.name().equals(name)) {
                        return mood;
                    }
                }
                return usual;
            }
            tagged |= line.startsWith("[message]");
        }
        return tagged ? null : usual;
    }

    /** Строка без метки {@code [message]}; отступы после неё сохраняются. */
    private static String untagged(String line) {
        if (!line.startsWith("[message]")) {
            return line;
        }
        String text = line.substring("[message]".length());
        return text.startsWith(" ") ? text.substring(1) : text;
    }

    /** Текст сообщения без строк-действий. */
    private static String body(Object value) {
        String joined = ConfigLines.from(value).joined();
        if (joined.indexOf('[') < 0) {
            return joined;
        }
        List<String> kept = new ArrayList<>();
        for (String line : joined.split("\n", -1)) {
            if (!line.startsWith("[ghast]") && ActionTextForm.parse(line) instanceof MessageAction) {
                kept.add(untagged(line));
            }
        }
        return String.join("\n", kept);
    }

    public String text(String key) {
        Object value = resolve(key);
        return renderer.render(value != null ? body(value) : key);
    }

    public String text(String key, Map<String, String> replacements) {
        Object value = resolve(key);
        return renderer.render(value != null ? body(value) : key, withDurations(replacements));
    }

    private volatile DisplayFormats formats = DisplayFormats.defaults("ru");

    /** Как показывать даты, длительности и списки (config.yml → formats). */
    public DisplayFormats formats() {
        return formats;
    }

    public AuthMessages formats(DisplayFormats formats) {
        this.formats = formats != null ? formats : this.formats;
        return this;
    }

    /**
     * Для каждого числового {seconds}/{timeout} добавляет {duration}/{timeout_duration} в выбранном виде
     * («5 мин 9 сек»), чтобы его можно было вставить в любой текст.
     */
    private Map<String, String> withDurations(Map<String, String> replacements) {
        if (replacements == null || replacements.isEmpty()) {
            return replacements;
        }
        Map<String, String> result = null;
        for (Map.Entry<String, String> entry : replacements.entrySet()) {
            String key = entry.getKey();
            String target = "seconds".equals(key) ? "duration" : key.endsWith("_seconds")
                ? key.substring(0, key.length() - "_seconds".length()) + "_duration"
                : "timeout".equals(key) ? "timeout_duration" : null;
            if (target == null || replacements.containsKey(target)) {
                continue;
            }
            try {
                long seconds = Long.parseLong(entry.getValue().trim());
                if (result == null) {
                    result = new java.util.HashMap<>(replacements);
                }
                result.put(target, formats.duration(seconds));
            } catch (RuntimeException ignored) {
                // не число — оставляем как есть
            }
        }
        return result != null ? result : replacements;
    }

    public List<String> lines(String key) {
        Object value = resolve(key);
        if (value instanceof List<?> list) {
            List<String> rendered = new ArrayList<>(list.size());
            for (Object item : list) {
                if (String.valueOf(item).startsWith("[ghast]")
                    || !(ActionTextForm.parse(String.valueOf(item)) instanceof MessageAction)) {
                    continue;
                }
                rendered.add(renderer.render(untagged(String.valueOf(item))));
            }
            return List.copyOf(rendered);
        }
        return List.of(text(key));
    }

    /** Экран {@code screen.<name>}: title, subtitle, speed и subtitle-speed. */
    public Screen screen(String name, Map<String, String> replacements) {
        String root = "screen." + name + ".";
        Duration speed = Screen.ticks(resolve(root + "speed"), Duration.ofMillis(100));
        return new Screen(frames(root + "title", replacements), frames(root + "subtitle", replacements),
            speed, Screen.ticks(resolve(root + "subtitle-speed"), speed));
    }

    private List<String> frames(String key, Map<String, String> replacements) {
        Object value = resolve(key);
        if (value == null) {
            return List.of();
        }
        List<?> list = value instanceof List<?> many ? many : List.of(value);
        return list.stream().map(item -> renderer.render(String.valueOf(item), withDurations(replacements))).toList();
    }

    private Object resolve(String key) {
        if (key == null) {
            return null;
        }
        Object direct = values.get(key);
        if (direct != null) {
            return direct;
        }
        Object kebabValue = values.get(key.replace('_', '-'));
        if (kebabValue != null) {
            return kebabValue;
        }
        return values.get(key.replace('-', '_'));
    }

    public String prompt(AuthStatus status) {
        return text("prompt." + status.name().toLowerCase(Locale.ROOT));
    }

    private volatile ViewPreferences views = new ViewPreferences(null);

    public ViewPreferences views() {
        return views;
    }

    public void views(ViewPreferences preferences) {
        this.views = preferences;
    }

    private final LoginSteps steps = new LoginSteps(this);

    /** Этапы входа: столбик в чате, боссбар и надпись на экране. */
    public LoginSteps steps() {
        return steps;
    }

    boolean passwordInChat() {
        return passwordInChat;
    }

    /** Значения карточки входа: {player}, {min}, {max}, {timeout_duration}. */
    Map<String, String> valuesFor(AuthStatus status, String player) {
        Map<String, String> values = new java.util.HashMap<>(cardValues);
        values.put("player", player);
        String registerTimeout = cardValues.get("register_timeout");
        if (status == AuthStatus.UNREGISTERED && registerTimeout != null) {
            values.put("timeout", registerTimeout);
        }
        return values;
    }

    /** Карточка с гастом в том виде, который выбрал игрок; в других форматах — только текст. */
    public String card(String key, UUID playerId, GhastCard.Mood mood, Map<String, String> replacements) {
        if (playerId != null) {
            views.remember(playerId, () -> draw(key, playerId, mood, replacements));
        }
        return draw(key, playerId, mood, replacements);
    }

    /** Карточка привязки в стиле этапов: с фигурой слева, если она включена, иначе просто строки. */
    public String linkCard(String key, UUID playerId, GhastCard.Mood mood, Map<String, String> replacements, boolean figure) {
        if (!figure || playerId == null || !steps.enabled()) {
            return card(key, playerId, mood, replacements);
        }
        views.remember(playerId, () -> steps.framed(playerId, mood, text(key, replacements)));
        return steps.framed(playerId, mood, text(key, replacements));
    }

    private volatile Map<String, String> cardValues = Map.of();
    private volatile boolean passwordInChat;

    /** Можно ли вводить пароль прямо в чат: от этого зависит подсказка {how} в приветствии. */
    public void passwordInChat(boolean allowed) {
        this.passwordInChat = allowed;
    }

    /** Значения из настроек, которые карточки подставляют всегда: {timeout}, {min}, {max}. */
    public void cardValues(Map<String, String> values) {
        this.cardValues = Map.copyOf(values);
    }

    private String draw(String key, UUID playerId, GhastCard.Mood mood, Map<String, String> replacements) {
        Map<String, String> values = new java.util.HashMap<>(cardValues);
        values.putAll(replacements);
        String body = text(key, values);
        // {how} — разметка с кликом, поэтому подставляется после остальных значений: те экранируются.
        if (body.contains("{how}")) {
            body = body.replace("{how}", text("prompt.how_" + (passwordInChat ? "chat_" : "command_")
                + (key.endsWith("unregistered") ? "register" : "login")));
        }
        GhastStyle style = formats.ghast();
        GhastCard.Mood shown = ghastMood(key, mood);
        if (format != MessageFormat.MINI_MESSAGE || !style.enabled() || shown == null) {
            return body;
        }
        return views.compact(playerId)
            ? GhastCard.compact(shown, body, text("view.to_full"))
            : GhastCard.full(style, shown, body, text("view.to_compact"));
    }

    /** Приветствие при входе; для остальных статусов — обычная подсказка. */
    public String welcome(AuthStatus status, String player, UUID playerId) {
        String column = playerId == null ? null : steps.chat(status, player, playerId);
        if (column != null && status != AuthStatus.TOTP_PENDING) {
            play(playerId, "welcome." + status.name().toLowerCase(Locale.ROOT), Map.of("player", player));
            return column;
        }
        if (status != AuthStatus.UNREGISTERED && status != AuthStatus.UNAUTHENTICATED) {
            play(playerId, "prompt." + status.name().toLowerCase(Locale.ROOT), Map.of("player", player));
            return prompt(status);
        }
        Map<String, String> values = new java.util.HashMap<>(Map.of("player", player));
        String registerTimeout = cardValues.get("register_timeout");
        if (status == AuthStatus.UNREGISTERED && registerTimeout != null) {
            values.put("timeout", registerTimeout);
        }
        play(playerId, "welcome." + status.name().toLowerCase(Locale.ROOT), values);
        return card("welcome." + status.name().toLowerCase(Locale.ROOT), playerId, GhastCard.Mood.IDLE, values);
    }

    /**
     * Сообщение об успешной регистрации. Пароль подставляется только в MiniMessage:
     * в шаблоне он стоит внутри всплывающей подсказки, поэтому экранируется дважды.
     */
    public String registered(String player, String password, UUID playerId) {
        if (playerId != null) {
            views.remember(playerId, null);
        }
        String card = draw("auth.registered", playerId, GhastCard.Mood.SUCCESS, Map.of("player", player));
        if (format != MessageFormat.MINI_MESSAGE) {
            return card.replace("{password}", "••••••");
        }
        String literal = password.replace("\\", "\\\\").replace("<", "\\<");
        return card.replace("{password}", literal.replace("\\", "\\\\").replace("'", "\\'"));
    }

    public MessageFormat format() {
        return format;
    }

    public MessageFormat getFormat() {
        return format;
    }

    public static AuthMessages of(Map<String, Object> values, MessageFormat format) {
        return new AuthMessages(values != null ? values : Map.of(), format != null ? format : MessageFormat.LEGACY);
    }

    public static AuthMessages load(String locale) {
        return load(locale, MessageFormat.LEGACY);
    }

    public static AuthMessages load(String locale, MessageFormat format) {
        return AuthMessagesYamlConfig.forLocale(locale).toAuthMessages(format != null ? format : MessageFormat.LEGACY)
            .formats(DisplayFormats.defaults(locale));
    }
}
