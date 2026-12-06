package ru.privatenull.pnauth.scout;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Оценка «этот столбец — то самое поле»: название до 40, содержимое до 50, свойства до 10. */
final class ScoutScoring {
    /** Из чего сложилась оценка столбца. */
    record Score(int name, int values, int traits, String seen) {
        int total() {
            return name + values + traits;
        }
    }

    private static final Pattern NICK = Pattern.compile("[A-Za-z0-9_]{2,16}");
    private static final Pattern UUID_TEXT = Pattern.compile("[0-9a-fA-F]{32}|[0-9a-fA-F-]{36}");
    private static final Pattern IPV4 = Pattern.compile("/?(\\d{1,3}\\.){3}\\d{1,3}(:\\d+)?");
    private static final Pattern HASH = Pattern.compile(
        "[$]2[abxy][$].{56}|[$]argon2.+|[$]SHA[$].+|(SHA256|SHA512|BCRYPT)[$].+|([0-9]+[$])?[./A-Za-z0-9]{31}"
            + "|[0-9a-fA-F]{40,128}([$:@][^ ]+)?|pbkdf2.+");
    private static final Pattern SALT = Pattern.compile("[./A-Za-z0-9+=]{4,64}");
    private static final Pattern MOMENT = Pattern.compile("(\\d{9,13})|(\\d{4}-\\d{2}-\\d{2}.*)");

    private ScoutScoring() {
    }

    static String plain(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    static Score score(ScoutRole role, String column, List<String> samples, boolean unique) {
        int name = nameScore(role, plain(column));
        List<String> filled = samples.stream().filter(value -> value != null && !value.isBlank()).toList();
        long matching = filled.stream().filter(value -> looksLike(role, value.trim())).count();
        int percent = filled.isEmpty() ? 0 : (int) (matching * 100 / filled.size());
        int values = percent / 2;
        int traits = 0;
        if ((role == ScoutRole.NAME || role == ScoutRole.UUID) && unique && !filled.isEmpty()) {
            traits = 10;
        } else if (role != ScoutRole.NAME && role != ScoutRole.UUID && !filled.isEmpty()) {
            // Пароль почти всегда заполнен и не повторяется, соль тоже; остальным достаточно быть заполненными.
            boolean secret = role == ScoutRole.PASSWORD || role == ScoutRole.SALT;
            traits = !secret || filled.stream().distinct().count() * 10 >= filled.size() * 8 ? 10 : 0;
        }
        // Название обещает одно, а внутри другое — верить такому столбцу нельзя.
        if (!filled.isEmpty() && percent < 20) {
            name /= 4;
            traits = 0;
        }
        return new Score(name, values, traits, percent + "% " + role.key());
    }

    private static int nameScore(ScoutRole role, String column) {
        List<String> words = role.words();
        int best = 0;
        for (int i = 0; i < words.size(); i++) {
            String word = words.get(i);
            // Чем раньше слово в списке, тем оно обычнее для этой роли.
            if (column.equals(word)) {
                best = Math.max(best, 40 - Math.min(i, 8));
            } else if (word.length() >= 4 && column.contains(word)) {
                best = Math.max(best, 22);
            } else if (word.length() >= 5 && distance(column, word) <= 1) {
                best = Math.max(best, 26);
            }
        }
        return best;
    }

    private static boolean looksLike(ScoutRole role, String value) {
        return switch (role) {
            case NAME -> NICK.matcher(value).matches() && !value.matches("\\d+");
            case UUID -> UUID_TEXT.matcher(value).matches();
            case PASSWORD -> HASH.matcher(value).matches();
            case SALT -> SALT.matcher(value).matches() && !HASH.matcher(value).matches();
            case LAST_IP, REGISTERED_IP -> IPV4.matcher(value).matches() || value.contains(":") && value.matches("[0-9a-fA-F:]+");
            case REGISTERED_AT, LAST_LOGIN -> MOMENT.matcher(value).matches();
            case PREMIUM -> value.matches("(?i)0|1|true|false") || UUID_TEXT.matcher(value).matches();
        };
    }

    private static int distance(String left, String right) {
        if (Math.abs(left.length() - right.length()) > 1) {
            return 2;
        }
        int[] previous = new int[right.length() + 1];
        for (int j = 0; j <= right.length(); j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= left.length(); i++) {
            int[] current = new int[right.length() + 1];
            current[0] = i;
            for (int j = 1; j <= right.length(); j++) {
                int swap = previous[j - 1] + (left.charAt(i - 1) == right.charAt(j - 1) ? 0 : 1);
                current[j] = Math.min(swap, Math.min(previous[j], current[j - 1]) + 1);
            }
            previous = current;
        }
        return previous[right.length()];
    }
}
