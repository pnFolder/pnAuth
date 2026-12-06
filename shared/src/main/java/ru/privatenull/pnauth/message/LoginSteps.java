package ru.privatenull.pnauth.message;

import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.api.AuthStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.time.Duration;
import java.time.LocalDate;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * Этапы входа: столбик в чате, дорожка в боссбаре и крупное действие на экране.
 * Поведение — {@code config.yml → interface.steps}, весь вид и тексты — {@code steps.*} в texts/login.yml:
 * {@code card} — строки в чате, {@code bar} — боссбар, {@code screen} — надпись по центру.
 */
public final class LoginSteps {
    private static final String HINT = "#AEB8C2";
    /** Высота карточки: ровно столько строк видно в закрытом чате. */
    private static final int ROWS = 10;

    private final AuthMessages messages;
    private final Set<UUID> repeating = ConcurrentHashMap.newKeySet();
    private final Set<UUID> paused = ConcurrentHashMap.newKeySet();
    private final Set<UUID> shown = ConcurrentHashMap.newKeySet();
    /** Кто сейчас проходит капчу и кто её уже прошёл: у них этапом больше. */
    private final Set<UUID> solving = ConcurrentHashMap.newKeySet();
    private final Set<UUID> solved = ConcurrentHashMap.newKeySet();
    /** Карточка капчи, чтобы прислать её ещё раз той же. */
    private final Map<UUID, String> captchaCards = new ConcurrentHashMap<>();
    private final Map<UUID, String[]> captchaMistakes = new ConcurrentHashMap<>();
    /** Когда прислать карточку заново. */
    private final Map<UUID, Long> resendAt = new ConcurrentHashMap<>();
    private final Map<UUID, Long> deadlines = new ConcurrentHashMap<>();
    /** Случайное число на вход: пока игрок входит, фигура рядом с карточкой не меняется. */
    private final Map<UUID, Long> logins = new ConcurrentHashMap<>();
    /** Ошибка, которую сейчас показываем в боссбаре и на экране. */
    private final Map<UUID, Trouble> troubles = new ConcurrentHashMap<>();
    private volatile Consumer<UUID> listener = id -> {
    };
    private volatile boolean repeatPassword = true;

    private record Trouble(LoginProblem problem, Map<String, String> values, long until) {
    }

    LoginSteps(AuthMessages messages) {
        this.messages = messages;
    }

    public boolean enabled() { return style().enabled() && messages.format() == MessageFormat.MINI_MESSAGE; }

    /** Нужно ли при регистрации повторять пароль: от этого зависит число этапов. */
    public void repeatPassword(boolean required) {
        this.repeatPassword = required;
    }

    /** Первый ввод пароля принят, ждём повтор ({@code false} — начинаем сначала). */
    public void repeating(UUID playerId, boolean value) {
        set(repeating, playerId, value);
    }

    /** Экран занят капчей: крупная надпись этапа пока не показывается. */
    public void pause(UUID playerId, boolean value) {
        set(paused, playerId, value);
    }

    /** Получил ли игрок столбик в чате и не занят ли экран: только тогда пишем крупно по центру. */
    public boolean onScreen(UUID playerId) { return enabled() && shown.contains(playerId) && !paused.contains(playerId); }

    /** Когда игрока отключат за то, что не вошёл: в карточке пишется, сколько осталось. */
    public void deadline(UUID playerId, Duration left) {
        deadlines.put(playerId, System.nanoTime() + left.toNanos());
    }

    private StepsStyle style() {
        return messages.formats().steps();
    }

    /** Настройки полосы сверху для этапов. */
    public StepsStyle.Bar barStyle() {
        return style().bossBar();
    }

    /** Кто сразу перерисует боссбар и надпись, когда появилась или пропала ошибка. */
    public void onChange(Consumer<UUID> consumer) { this.listener = consumer; }

    /** Сколько секунд осталось на вход. */
    public long remaining(UUID playerId) {
        Long deadline = deadlines.get(playerId);
        return deadline == null ? 0L : Math.max(0L, Math.round((deadline - System.nanoTime()) / 1_000_000_000.0));
    }

    /** Идёт ли сейчас показ ошибки: боссбар в это время красится в error-color. */
    public boolean failing(UUID playerId) { return trouble(playerId) != null; }

    private Trouble trouble(UUID playerId) {
        Trouble trouble = troubles.get(playerId);
        return trouble != null && System.nanoTime() < trouble.until() - 300_000_000L ? trouble : null;
    }

    /** Шаблон из {@code steps.*} с подставленными {имя}: значения — парами. */
    private String template(Message message, String... pairs) {
        String result = messages.text(message);
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            result = result.replace('{' + pairs[i] + '}', pairs[i + 1]);
        }
        return result;
    }

    /** Где этап относительно текущего: так выбирается его строка в карточке и в боссбаре. */
    private enum State { DONE, CURRENT, FAILED, LATER }

    private static Message cardLine(State state) {
        return switch (state) {
            case DONE -> Config.TEXTS.LOGIN.STEPS.CARD.DONE;
            case CURRENT -> Config.TEXTS.LOGIN.STEPS.CARD.CURRENT;
            case FAILED -> Config.TEXTS.LOGIN.STEPS.CARD.FAILED;
            case LATER -> Config.TEXTS.LOGIN.STEPS.CARD.LATER;
        };
    }

    private static Message barPart(State state) {
        return switch (state) {
            case DONE -> Config.TEXTS.LOGIN.STEPS.BAR.PARTS.DONE;
            case CURRENT, FAILED -> Config.TEXTS.LOGIN.STEPS.BAR.PARTS.CURRENT;
            case LATER -> Config.TEXTS.LOGIN.STEPS.BAR.PARTS.LATER;
        };
    }

    private void schedule(UUID playerId, Duration delay) {
        if (delay.isZero()) {
            resendAt.remove(playerId);
        } else {
            resendAt.put(playerId, System.nanoTime() + delay.toNanos());
        }
    }

    private boolean hurry(UUID playerId) {
        Long deadline = deadlines.get(playerId);
        return deadline != null && deadline - System.nanoTime() <= style().hurryAt().toNanos() + 500_000_000L;
    }

    /** Пора прислать карточку заново, пока прежняя не погасла. */
    public boolean resendDue(UUID playerId) {
        Long due = resendAt.get(playerId);
        // Проверяют раз в секунду: небольшой запас, чтобы «1s» не превращалась в две.
        return onScreen(playerId) && due != null && System.nanoTime() >= due - 300_000_000L;
    }

    /** В чат ушло другое сообщение: карточка не должна сразу вытеснить его. */
    public void postpone(UUID playerId) {
        if (resendAt.containsKey(playerId)) {
            schedule(playerId, style().repeatEvery());
        }
    }

    /**
     * Итоговая карточка: все этапы пройдены. {@code null}, если игрок входил не по этапам.
     */
    public String done(String password, String player, UUID playerId) {
        if (!enabled() || playerId == null || !shown.contains(playerId)) {
            return null;
        }
        messages.views().remember(playerId, null);
        Map<String, String> values = messages.valuesFor(AuthStatus.AUTHENTICATED, player);
        StringBuilder card = new StringBuilder("\n ")
            .append(say(password != null ? Config.TEXTS.LOGIN.STEPS.WELCOME_NEW : Config.TEXTS.LOGIN.STEPS.WELCOME_BACK, values)).append("\n\n");
        int count = password != null && repeatPassword ? 2 : 1;
        card.append(template(Config.TEXTS.LOGIN.STEPS.JOIN.PASSED, "dots", "●".repeat(count), "count", Integer.toString(count)))
            .append('\n').append(template(Config.TEXTS.LOGIN.STEPS.CARD.RESULT, "step", say(Config.TEXTS.LOGIN.STEPS.JOIN.DONE, values)))
            .append('\n').append(say(Config.TEXTS.LOGIN.STEPS.JOIN.WISH, values))
            .append(password != null ? messages.passwordLines(password) : "");
        String result = beside(player, playerId, GhastCard.Mood.SUCCESS, card.toString());
        forget(playerId);
        return result;
    }

    /** Карточка «Защитить аккаунт?»; {@code null}, если этапы выключены. */
    public String offer(UUID playerId, String player, Map<String, String> methods, String time) {
        return enabled() && shown.contains(playerId)
            ? "\n".repeat(style().chatGap()) + OfferCard.build(this, messages, playerId, player, methods, time) : null;
    }

    public void forget(UUID playerId) {
        resendAt.remove(playerId);
        deadlines.remove(playerId);
        repeating.remove(playerId);
        paused.remove(playerId);
        shown.remove(playerId);
        solving.remove(playerId);
        solved.remove(playerId);
        captchaCards.remove(playerId);
        captchaMistakes.remove(playerId);
        logins.remove(playerId);
        troubles.remove(playerId);
    }

    private static void set(Set<UUID> set, UUID playerId, boolean value) {
        if (value) {
            set.add(playerId);
        } else {
            set.remove(playerId);
        }
    }

    private static boolean staged(AuthStatus status) {
        return status == AuthStatus.UNREGISTERED || status == AuthStatus.UNAUTHENTICATED
            || status == AuthStatus.TOTP_PENDING;
    }

    private List<LoginStage> steps(AuthStatus status) {
        List<LoginStage> result = new ArrayList<>();
        if (status == AuthStatus.UNREGISTERED) {
            result.add(LoginStage.REGISTER);
            if (repeatPassword) {
                result.add(LoginStage.REPEAT);
            }
        } else {
            result.add(LoginStage.LOGIN);
            if (status == AuthStatus.TOTP_PENDING) {
                result.add(LoginStage.TOTP);
            }
        }
        result.add(LoginStage.JOIN);
        return result;
    }

    private int current(AuthStatus status, UUID playerId) {
        if (status == AuthStatus.TOTP_PENDING) {
            return 1;
        }
        return status == AuthStatus.UNREGISTERED && repeatPassword && repeating.contains(playerId) ? 1 : 0;
    }

    private String hint(LoginStage step, Map<String, String> values, boolean passwordInChat) {
        return messages.text(passwordInChat ? step.hint() : step.hintCommand(), values);
    }

    /**
     * Игрок получил капчу: первым этапом становится «Проверка». {@code task} — что сделать с картой в руке;
     * тогда готовится карточка с гастом. {@code null} — задание рисуется строками чата, карточка не нужна.
     */
    public void captcha(AuthStatus status, String player, UUID playerId, Message task) {
        solving.add(playerId);
        solved.remove(playerId);
        captchaCards.remove(playerId);
        captchaMistakes.remove(playerId);
        if (task != null && enabled() && staged(status)) {
            captchaMistakes.put(playerId, new String[] {captchaDraw(status, player, playerId, task, 1),
                captchaDraw(status, player, playerId, task, 2)});
            captchaCards.put(playerId, captchaDraw(status, player, playerId, task, 0));
            messages.views().remember(playerId, () -> captchaDraw(status, player, playerId, task, 0));
        }
        listener.accept(playerId);
    }

    /**
     * Рамка капчи, которая рисуется строками чата: возвращает верх (этап и задание), а низ (как ответить и
     * кнопка) остаётся в {@link #captchaCard}. Гаста здесь нет: он вытеснил бы сам рисунок из чата.
     * {@code null} — этапы выключены.
     */
    public String captchaFrame(UUID playerId, Message task) {
        if (!enabled() || !solving.contains(playerId)) {
            return null;
        }
        Map<String, String> values = Map.of();
        String rule = say(Config.TEXTS.LOGIN.STEPS.CAPTCHA.RULE, values);
        captchaCards.put(playerId, rule + '\n' + template(Config.TEXTS.LOGIN.STEPS.CAPTCHA.FOOTER,
            "hint", hint(LoginStage.CAPTCHA, values, messages.passwordInChat()))
            + " <click:run_command:'/captcha'>" + say(Config.TEXTS.LOGIN.STEPS.CAPTCHA.AGAIN, values) + "</click>");
        return "\n".repeat(style().chatGap()) + template(Config.TEXTS.LOGIN.STEPS.CAPTCHA.HEADER,
            "step", messages.text(LoginStage.CAPTCHA.title(), values), "task", messages.text(task, values)) + '\n' + rule;
    }

    /** Карточка текущей капчи или {@code null}, если её нет. */
    public String captchaCard(UUID playerId) { return captchaCards.get(playerId); }

    public void captchaSolved(UUID playerId) {
        if (solving.remove(playerId)) {
            solved.add(playerId);
        }
        captchaCards.remove(playerId);
        messages.views().remember(playerId, null);
        listener.accept(playerId);
    }

    /** Карточка с пометкой вместо подсказок: 1 — «Неверный ответ», 2 — «Новое задание»; {@code null} — карточки нет. */
    public String captchaMistake(UUID playerId, int note) {
        String[] cards = captchaMistakes.get(playerId);
        return cards == null ? null : cards[note - 1];
    }

    private String captchaDraw(AuthStatus status, String player, UUID playerId, Message task, int note) {
        List<LoginStage> steps = steps(status, playerId);
        Map<String, String> values = messages.valuesFor(status, player);
        StringBuilder card = new StringBuilder("\n ").append(say(Config.TEXTS.LOGIN.STEPS.GREETING, values)).append('\n');
        // Девять строк рядом с гастом: при длинной дорожке пустая строка под приветствием не помещается.
        if (steps.size() < 4) {
            card.append('\n');
        }
        // Пометка заменяет сам заголовок этапа: «Неверный ответ» (красным) или «Новое задание».
        var texts = Config.TEXTS.LOGIN.STEPS.CAPTCHA;
        String title = note == 0 ? messages.text(LoginStage.CAPTCHA.title(), values) : say(note == 1 ? texts.WRONG : texts.NEW, values);
        card.append(template(note == 1 ? Config.TEXTS.LOGIN.STEPS.CARD.FAILED : Config.TEXTS.LOGIN.STEPS.CARD.CURRENT, "step", title)).append('\n')
            .append(template(Config.TEXTS.LOGIN.STEPS.CARD.HINT, "hint",
                note == 0 ? messages.text(task, values) : say(note == 1 ? texts.WRONG_ADVICE : texts.NEW_ADVICE, values)))
            .append('\n')
            .append(template(Config.TEXTS.LOGIN.STEPS.CARD.HINT, "hint", hint(LoginStage.CAPTCHA, values, messages.passwordInChat())))
            .append('\n');
        for (LoginStage step : steps.subList(1, steps.size())) {
            card.append(template(Config.TEXTS.LOGIN.STEPS.CARD.LATER, "step", messages.text(step.title(), values))).append('\n');
        }
        card.append("<click:run_command:'/captcha'>").append(say(Config.TEXTS.LOGIN.STEPS.CAPTCHA.AGAIN, values)).append("</click>");
        return beside(player, playerId, GhastCard.Mood.IDLE, card.toString());
    }

    /** Этапы игрока вместе с капчей, если она была. */
    private List<LoginStage> steps(AuthStatus status, UUID playerId) {
        List<LoginStage> result = steps(status);
        if (playerId != null && (solving.contains(playerId) || solved.contains(playerId))) {
            result.add(0, LoginStage.CAPTCHA);
        }
        return result;
    }

    /** Номер этапа в списке {@link #steps(AuthStatus, UUID)}. */
    private int position(AuthStatus status, UUID playerId) {
        if (playerId != null && solving.contains(playerId)) {
            return 0;
        }
        return current(status, playerId) + (playerId != null && solved.contains(playerId) ? 1 : 0);
    }

    /** Столбик этапов для чата; {@code null} — этапов нет (выключены или статус не про вход). */
    public String chat(AuthStatus status, String player, UUID playerId) {
        if (!enabled() || !staged(status)) {
            return null;
        }
        shown.add(playerId);
        schedule(playerId, style().repeatEvery());
        if (troubles.remove(playerId) != null) {
            listener.accept(playerId);
        }
        // «Краткий вид» перерисовывает этот же столбик без гаста.
        messages.views().remember(playerId, () -> draw(status, player, playerId, null, Map.of()));
        return draw(status, player, playerId, null, Map.of());
    }

    /**
     * Тот же столбик с ошибкой под текущим этапом: {@code problem} — какая ({@code steps.error.*}).
     * {@code null}, если игрок идёт не по этапам.
     */
    public String error(LoginProblem problem, AuthStatus status, String player, UUID playerId, Map<String, String> extra) {
        if (playerId == null || !enabled() || !shown.contains(playerId) || !staged(status)) {
            return null;
        }
        Duration show = style().afterError().isZero() ? style().repeatEvery() : style().afterError();
        schedule(playerId, show);
        troubles.put(playerId, new Trouble(problem, Map.copyOf(extra),
            System.nanoTime() + (show.isZero() ? Duration.ofSeconds(3) : show).toNanos()));
        listener.accept(playerId);
        messages.views().remember(playerId, () -> draw(status, player, playerId, problem, extra));
        return draw(status, player, playerId, problem, extra);
    }

    /** Столбик ожидания подтверждения в мессенджере; {@code null} — этапы выключены. */
    public String waiting(String player, UUID playerId, String service, String clock) {
        if (!enabled()) {
            return null;
        }
        resendAt.remove(playerId);
        troubles.remove(playerId);
        Map<String, String> values = Map.of("service", service, "time", clock, "player", player);
        StepsStyle.Waiting shown = style().waiting();
        String card = "\n " + say(Config.TEXTS.MESSENGERS.VERIFICATION.HEADING, values) + "\n\n"
            + template(Config.TEXTS.LOGIN.STEPS.CARD.DONE, "step", say(Config.TEXTS.MESSENGERS.VERIFICATION.PASSWORD, values)) + '\n'
            + template(Config.TEXTS.LOGIN.STEPS.CARD.CURRENT, "step", say(Config.TEXTS.MESSENGERS.VERIFICATION.STEP, values)) + '\n'
            + (shown.showHint() ? template(Config.TEXTS.LOGIN.STEPS.CARD.HINT, "hint", say(Config.TEXTS.MESSENGERS.VERIFICATION.HINT, values)) + '\n' : "")
            + template(Config.TEXTS.LOGIN.STEPS.CARD.LATER, "step", say(Config.TEXTS.LOGIN.STEPS.JOIN.NAME, values))
            + (shown.showTime() ? "\n\n" + template(Config.TEXTS.LOGIN.STEPS.CARD.TIME, "text", say(Config.TEXTS.MESSENGERS.VERIFICATION.TIME, values)) : "");
        messages.views().remember(playerId, () -> beside(player, playerId, GhastCard.Mood.IDLE, card));
        return beside(player, playerId, GhastCard.Mood.IDLE, card);
    }

    /** Столбик рядом с гастом в 10 строк: тексту девять, последняя под кнопку вида. */
    private String draw(AuthStatus status, String player, UUID playerId, LoginProblem problem, Map<String, String> extra) {
        List<LoginStage> steps = steps(status, playerId);
        int current = position(status, playerId);
        Map<String, String> values = messages.valuesFor(status, player);
        values.putAll(extra);
        Long deadline = deadlines.get(playerId);
        boolean hurry = hurry(playerId);
        if (deadline != null) {
            long seconds = Math.max(0L, Math.round((deadline - System.nanoTime()) / 1_000_000_000.0));
            values.put("timeout_duration", messages.formats().duration(seconds));
            values.put("timeout", Long.toString(seconds));
        }
        // Рядом с гастом помещается девять строк: пустые строки ставим, только пока есть запас (с капчей этапов больше).
        int spare = 9 - (4 + steps.size() + (problem != null ? 1 : 0));
        StringBuilder card = new StringBuilder("\n ").append(say(Config.TEXTS.LOGIN.STEPS.GREETING, values)).append(spare > 0 ? "\n\n" : "\n");
        for (int i = 0; i < steps.size(); i++) {
            LoginStage step = steps.get(i);
            State state = i < current ? State.DONE : i != current ? State.LATER : problem != null ? State.FAILED : State.CURRENT;
            // Линии между этапами нет: шрифт Minecraft рисует её обрубками. Где игрок, говорит цвет точки.
            card.append(template(cardLine(state), "step", messages.text(step.title(), values))).append('\n');
            if (i == current && problem != null) {
                card.append(template(Config.TEXTS.LOGIN.STEPS.CARD.ERROR, "error", messages.text(problem.text(), values)))
                    .append('\n')
                    .append(template(Config.TEXTS.LOGIN.STEPS.CARD.ADVICE, "advice", messages.text(problem.advice(), values)))
                    .append('\n');
            } else if (i == current) {
                card.append(template(Config.TEXTS.LOGIN.STEPS.CARD.HINT, "hint", hint(step, values, messages.passwordInChat()))).append('\n');
            }
        }
        if (problem == null && spare > 1) { card.append('\n'); }
        card.append(template(hurry ? Config.TEXTS.LOGIN.STEPS.CARD.TIME_HURRY : Config.TEXTS.LOGIN.STEPS.CARD.TIME, "text", say(Config.TEXTS.LOGIN.STEPS.TIME, values)));
        GhastCard.Mood mood = problem != null ? GhastCard.Mood.ERROR : hurry ? GhastCard.Mood.URGENT : GhastCard.Mood.IDLE;
        return beside(player, playerId, mood, card.toString());
    }

    private String beside(String player, UUID playerId, GhastCard.Mood mood, String card) {
        String gap = "\n".repeat(style().chatGap());
        GhastStyle style = messages.formats().ghast();
        if (!style.enabled()) {
            return gap + "\n" + card + "\n";
        }
        return gap + (messages.views().compact(playerId)
            ? plain(card, say(Config.TEXTS.LOGIN.VIEW.TO_FULL, Map.of()))
            : full(figure(player, playerId).style(style), mood, card));
    }

    /** Любые строки (до девяти) рядом с фигурой, как карточка этапов. */
    String framed(UUID playerId, GhastCard.Mood mood, String body) {
        GhastStyle style = messages.formats().ghast();
        if (!style.enabled()) {
            return body;
        }
        Figures.Figure figure = Figures.pick(style().figure(), "", playerId, System.nanoTime(),
            LocalDate.now(messages.formats().zone()));
        return messages.views().compact(playerId)
            ? plain(body, say(Config.TEXTS.LOGIN.VIEW.TO_FULL, Map.of()))
            : full(figure.style(style), mood, body);
    }

    private Figures.Figure figure(String player, UUID playerId) {
        long login = logins.computeIfAbsent(playerId, id -> ThreadLocalRandom.current().nextLong());
        LocalDate today = LocalDate.now(messages.formats().zone());
        return Figures.pick(style().figure(), player, playerId, login, today);
    }

    /**
     * {@code /pnauth figures}: без id — список всех фигур с кнопками, с id — как она выглядит.
     * Первая строка каждого ответа говорит, какое правило стоит сейчас.
     */
    public List<String> figures(String id) {
        boolean ru = messages.formats().russian();
        boolean rich = messages.format() == MessageFormat.MINI_MESSAGE;
        Figures.Figure wanted = Figures.find(id);
        if (wanted == null) {
            StringBuilder list = new StringBuilder();
            for (Figures.Figure figure : Figures.all()) {
                String name = ru ? figure.name() : figure.nameEn();
                list.append(list.length() == 0 ? "" : ", ").append(rich
                    ? "<click:run_command:'/pnauth figures " + figure.id() + "'><hover:show_text:'" + name + "'>"
                        + paint(figure.top(), figure.id()) + "</hover></click>"
                    : figure.id());
            }
            String head = (ru ? "Фигуры (" + Figures.all().size() + "), сейчас interface.steps.figure: "
                : "Figures (" + Figures.all().size() + "), interface.steps.figure is ") + style().figure();
            List<String> unknown = Figures.unknown(style().figure());
            if (!unknown.isEmpty()) {
                head += (ru ? ". Нет в login/screen.yml: " : ". Missing in login/screen.yml: ") + String.join(", ", unknown);
            }
            return List.of(head, list.toString());
        }
        String title = (ru ? wanted.name() : wanted.nameEn()) + " (" + wanted.id() + ")";
        if (!rich) {
            return List.of(title);
        }
        String body = "\n\n\n " + paint(wanted.top(), title) + "\n\n " + paint(HINT, "↳ interface.steps.figure: " + wanted.id());
        return List.of(full(wanted.style(messages.formats().ghast()), GhastCard.Mood.IDLE, body,
            " <click:run_command:'/pnauth figures'>" + paint(HINT, ru ? "↳ все фигуры" : "↳ all figures") + "</click>"));
    }

    /** Краткий вид: те же строки и отступы, что и рядом с гастом, только без рисунка. */
    private static String plain(String card, String viewButton) {
        List<String> lines = new ArrayList<>(List.of(card.split("\n", -1)));
        while (lines.size() < ROWS - 1) {
            lines.add("");
        }
        lines.add(viewButton.startsWith(" ") ? viewButton : " " + viewButton);
        // Слева два пробела, как перед гастом: у строк карточки свой один, добавляется второй.
        lines.replaceAll(line -> line.isEmpty() ? line : " " + line);
        return String.join("\n", lines);
    }

    /** Без пустых строк сверху и снизу: иначе верх карточки уезжает из закрытого чата. */
    private String full(GhastStyle style, GhastCard.Mood mood, String body) {
        return full(style, mood, body, say(Config.TEXTS.LOGIN.VIEW.TO_COMPACT, Map.of()));
    }

    private static String full(GhastStyle style, GhastCard.Mood mood, String body, String button) {
        String card = GhastCard.full(tall(style), mood, body, button);
        return card.substring(1, card.length() - 1);
    }

    /** Гаст из настроек, вытянутый до десяти строк: повторяются строки тела над глазами и под ртом. */
    private static GhastStyle tall(GhastStyle style) {
        List<String> shape = new ArrayList<>(style.shape());
        boolean top = true;
        while (shape.size() < ROWS) {
            int row = 0;
            if (!top) {
                for (int i = shape.size() - 1; i > 0; i--) {
                    if (shape.get(i).chars().allMatch(c -> c == 'X')) {
                        row = i;
                        break;
                    }
                }
            }
            shape.add(row, shape.get(row));
            top = !top;
        }
        return new GhastStyle(style.enabled(), shape, style.body(), style.empty(), style.faces());
    }

    /**
     * Надпись боссбара: {@code steps.bar.text} — любой свой текст. {steps} и {time} собираются из
     * {@code steps.bar.parts}, но пользоваться ими не обязательно.
     */
    public String bar(AuthStatus status, String player, UUID playerId, String clock) {
        List<LoginStage> steps = steps(status, playerId);
        int current = position(status, playerId);
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < steps.size(); i++) {
            if (i > 0) {
                line.append(template(Config.TEXTS.LOGIN.STEPS.BAR.PARTS.SEPARATOR));
            }
            State state = i < current ? State.DONE : i == current ? State.CURRENT : State.LATER;
            line.append(template(barPart(state),
                "step", messages.text(steps.get(i).shortName()),
                "number", Integer.toString(i + 1)));
        }
        String time = template(hurry(playerId) ? Config.TEXTS.LOGIN.STEPS.BAR.PARTS.TIME_HURRY : Config.TEXTS.LOGIN.STEPS.BAR.PARTS.TIME, "time", clock);
        Trouble trouble = trouble(playerId);
        if (trouble != null) {
            return template(Config.TEXTS.LOGIN.STEPS.BAR.ERROR,
                "error", messages.text(trouble.problem().text(), trouble.values()),
                "advice", messages.text(trouble.problem().advice(), trouble.values()),
                "time", time, "clock", clock, "player", player);
        }
        LoginStage stage = steps.get(current);
        Map<String, String> values = messages.valuesFor(status, player);
        return template(Config.TEXTS.LOGIN.STEPS.BAR.TEXT,
            "steps", line.toString(),
            "step", messages.text(stage.title(), values),
            "hint", hint(stage, values, messages.passwordInChat()),
            "time", time, "clock", clock,
            "number", Integer.toString(current + 1),
            "total", Integer.toString(steps.size()),
            "player", player);
    }

    /** Крупная надпись: {@code [0]} — крупно, {@code [1]} — мелко. {@code null}, если экран сейчас не наш. */
    public String[] title(AuthStatus status, String player, UUID playerId) {
        if (!onScreen(playerId) || !style().screenTitle() || !staged(status)) {
            return null;
        }
        Trouble trouble = trouble(playerId);
        if (trouble != null) {
            String error = messages.text(trouble.problem().text(), trouble.values());
            String advice = messages.text(trouble.problem().advice(), trouble.values());
            return new String[] {
                template(Config.TEXTS.LOGIN.STEPS.SCREEN.ERROR_TITLE, "error", error, "advice", advice),
                template(Config.TEXTS.LOGIN.STEPS.SCREEN.ERROR_SUBTITLE, "error", error, "advice", advice)
            };
        }
        LoginStage step = steps(status, playerId).get(position(status, playerId));
        Map<String, String> values = messages.valuesFor(status, player);
        String name = messages.text(step.title(), values);
        String hint = hint(step, values, messages.passwordInChat());
        return new String[] {
            template(Config.TEXTS.LOGIN.STEPS.SCREEN.TITLE, "step", name, "hint", hint),
            template(Config.TEXTS.LOGIN.STEPS.SCREEN.SUBTITLE, "step", name, "hint", hint)
        };
    }

    private static String paint(String color, String text) {
        return "<color:" + color + ">" + text + "</color>";
    }

    private String say(Message message, Map<String, String> values) {
        return messages.text(message, values);
    }
}
