package ru.privatenull.pnauth.security;


import ru.privatenull.pnauth.config.files.LoginMethodsFile;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Одноразовая капча игрока: ответ только печатается, вариантов на выбор нет. */
public class ClickCaptchaService {
    private final LoginMethodsFile.Captcha settings;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final Map<UUID, State> states = new ConcurrentHashMap<>();

    public ClickCaptchaService(LoginMethodsFile.Captcha settings) {
        this(settings, Clock.systemUTC());
    }

    public ClickCaptchaService(LoginMethodsFile.Captcha settings, Clock clock) {
        this.settings = settings;
        this.clock = clock;
    }

    public boolean enabled() {
        return settings.ENABLED;
    }

    public boolean verified(UUID playerId) {
        if (!settings.ENABLED) {
            return true;
        }
        State state = states.get(playerId);
        return state != null && state.verified();
    }

    /** Есть ли ещё действующая проверка, на которую игрок не ответил. */
    public boolean pending(UUID playerId) {
        State state = states.get(playerId);
        return state != null && !state.verified() && clock.millis() <= state.expiresAt();
    }

    /** Картинка на карту: ответ только печатается. */
    public Challenge issueImage(UUID playerId) {
        LoginMethodsFile.MapCaptcha image = settings.MAP;
        String type = pick(image.TASKS);
        String shown;
        String answer;
        if ("sequence".equals(type)) {
            String[] row = sequence();
            shown = row[0];
            answer = row[1];
        } else if ("digit_sum".equals(type)) {
            int number = 100 + random.nextInt(900);
            shown = Integer.toString(number);
            answer = Integer.toString(number / 100 + number / 10 % 10 + number % 10);
        } else if ("double".equals(type)) {
            int number = 11 + random.nextInt(39);
            shown = Integer.toString(number);
            answer = Integer.toString(number * 2);
        } else if ("largest".equals(type) || "smallest".equals(type)) {
            int[] numbers = random.ints(3, 10, 100).distinct().toArray();
            if (numbers.length < 3 || numbers[0] == numbers[1] || numbers[1] == numbers[2] || numbers[0] == numbers[2]) {
                numbers = new int[] {12, 47, 35};
            }
            shown = numbers[0] + " " + numbers[1] + " " + numbers[2];
            answer = Integer.toString("largest".equals(type)
                ? java.util.Arrays.stream(numbers).max().orElse(0) : java.util.Arrays.stream(numbers).min().orElse(0));
        } else if ("reverse".equals(type)) {
            shown = Integer.toString(1000 + random.nextInt(9000));
            answer = new StringBuilder(shown).reverse().toString();
        } else if ("math".equals(type)) {
            int left = 10 + random.nextInt(40);
            int right = 2 + random.nextInt(8);
            boolean minus = random.nextBoolean();
            shown = left + (minus ? "-" : "+") + right;
            answer = Integer.toString(minus ? left - right : left + right);
        } else {
            StringBuilder code = new StringBuilder();
            for (int i = image.MIN_LENGTH + random.nextInt(image.MAX_LENGTH - image.MIN_LENGTH + 1); i > 0; i--) {
                code.append(image.ALPHABET.charAt(random.nextInt(image.ALPHABET.length())));
            }
            shown = code.toString();
            answer = shown;
        }
        store(playerId, answer);
        return new Challenge("map_" + type, "map", answer, List.of(),
            CaptchaImage.draw(shown, image.EFFECTS, image.RANDOM_EFFECTS, random));
    }

    private void store(UUID playerId, String answer) {
        states.put(playerId, new State(answer, clock.millis() + settings.ANSWER_TIME.toMillis(), false));
    }

    /** Задание рисунком в чате. */
    public Challenge issue(UUID playerId) {
        String type = pick(settings.CHAT.TASKS);
        String shown;
        String answer;
        switch (type) {
            case "code" -> {
                answer = Integer.toString(1000 + random.nextInt(9000));
                shown = answer;
            }
            case "sequence" -> {
                String[] row = sequence();
                shown = row[0];
                answer = row[1];
            }
            default -> {
                int total = 2 + random.nextInt(8);
                StringBuilder example = new StringBuilder().append(total);
                for (int i = 1 + random.nextInt(2); i > 0; i--) {
                    int value = 1 + random.nextInt(8);
                    // Промежуточный итог не уходит ниже нуля.
                    boolean minus = total >= value && random.nextBoolean();
                    total += minus ? -value : value;
                    example.append(minus ? '-' : '+').append(value);
                }
                answer = Integer.toString(total);
                shown = example.toString();
            }
        }
        String style = pick(settings.CHAT.STYLES);
        store(playerId, answer);
        return new Challenge(type, style, answer, CaptchaArt.draw(shown, style, random), null);
    }

    /** Три числа ряда и четвёртое, которое надо назвать. */
    private String[] sequence() {
        int step = 1 + random.nextInt(9);
        int start = random.nextInt(20);
        if (random.nextBoolean()) {
            start += 3 * step;
            step = -step;
        }
        return new String[] {start + " " + (start + step) + " " + (start + 2 * step), Integer.toString(start + 3 * step)};
    }

    private String pick(List<String> values) {
        return values.get(random.nextInt(values.size()));
    }

    /** Напечатанный ответ; регистр не важен. */
    public Result answer(UUID playerId, String typed) {
        while (true) {
            State state = states.get(playerId);
            if (state == null || state.verified()) {
                return Result.EXPIRED;
            }
            if (clock.millis() > state.expiresAt()) {
                if (states.remove(playerId, state)) {
                    return Result.EXPIRED;
                }
                continue;
            }
            if (state.answer().equalsIgnoreCase(typed.trim())) {
                if (states.replace(playerId, state, state.asVerified())) {
                    return Result.SUCCESS;
                }
                continue;
            }
            // Неверный ответ сжигает задание. Сколько ошибок прощается, считает CaptchaGuard.
            if (states.remove(playerId, state)) {
                return Result.INVALID;
            }
        }
    }

    public void clear(UUID playerId) {
        states.remove(playerId);
    }

    public void clearAll() {
        states.clear();
    }

    public record Challenge(String type, String style, String answer, List<String> art, byte[] image) {
    }

    public enum Result {
        SUCCESS,
        INVALID,
        EXPIRED
    }

    private record State(String answer, long expiresAt, boolean verified) {
        State asVerified() {
            return new State("", Long.MAX_VALUE, true);
        }
    }
}
