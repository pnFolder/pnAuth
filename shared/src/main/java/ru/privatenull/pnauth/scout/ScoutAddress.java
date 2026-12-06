package ru.privatenull.pnauth.scout;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Что дал администратор: файл, папку плагина, адрес вида {@code mysql://} или готовый {@code jdbc:}. */
public record ScoutAddress(String url, String user, String password) {
    /** Почему не подключиться: чтобы сказать человеку, что делать. */
    public enum Problem {
        NO_FILE, NO_DATABASE_IN_FOLDER, SEVERAL_DATABASES, NOT_RECOGNIZED,
        WRONG_PASSWORD, UNREACHABLE, UNKNOWN_DATABASE, NO_DRIVER, OTHER
    }

    /** Отказ с причиной; {@code detail} — что показать рядом (например, найденные файлы), без паролей. */
    public static final class Refused extends RuntimeException {
        private final Problem problem;

        Refused(Problem problem, String detail) {
            super(detail);
            this.problem = problem;
        }

        public Problem problem() {
            return problem;
        }
    }

    public static ScoutAddress resolve(String input, String user, String password) {
        String text = input.trim();
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.startsWith("jdbc:")) {
            return new ScoutAddress(text, user, password);
        }
        if (lower.startsWith("mongodb://") || lower.startsWith("mongodb+srv://")) {
            return new ScoutAddress(text, "", "");
        }
        if (lower.matches("(mysql|mariadb|postgres|postgresql)://.*")) {
            return server(text, user, password);
        }
        return file(Path.of(text), user, password);
    }

    /** Причина по ответу базы: коды SQLState общие для драйверов. */
    public static Problem explain(SQLException error) {
        String state = error.getSQLState() == null ? "" : error.getSQLState();
        String message = String.valueOf(error.getMessage()).toLowerCase(Locale.ROOT);
        if (message.contains("no suitable driver")) {
            return Problem.NO_DRIVER;
        }
        if (state.startsWith("28") || message.contains("access denied") || message.contains("authentication failed")) {
            return Problem.WRONG_PASSWORD;
        }
        if (state.equals("3D000") || message.contains("unknown database")) {
            return Problem.UNKNOWN_DATABASE;
        }
        return state.startsWith("08") || message.contains("communications link") || message.contains("connection refused")
            ? Problem.UNREACHABLE : Problem.OTHER;
    }

    private static ScoutAddress server(String text, String user, String password) {
        URI uri;
        try {
            uri = URI.create(text);
        } catch (IllegalArgumentException broken) {
            // Исключение URI содержит всю строку вместе с паролем, поэтому его не передаём дальше.
            throw new Refused(Problem.NOT_RECOGNIZED, "");
        }
        if (uri.getHost() == null) {
            throw new Refused(Problem.NOT_RECOGNIZED, "");
        }
        String login = user;
        String secret = password;
        if (uri.getRawUserInfo() != null) {
            String[] parts = uri.getRawUserInfo().split(":", 2);
            login = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
            secret = parts.length > 1 ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8) : password;
        }
        String scheme = uri.getScheme().toLowerCase(Locale.ROOT).replace("postgres", "postgresql").replace("sqlql", "sql");
        String url = "jdbc:" + scheme + "://" + uri.getHost() + (uri.getPort() > 0 ? ":" + uri.getPort() : "")
            + uri.getRawPath() + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
        return new ScoutAddress(url, login, secret);
    }

    private static ScoutAddress file(Path path, String user, String password) {
        if (!Files.exists(path)) {
            // SQLite создал бы пустую базу на месте опечатки, поэтому проверяем сами.
            throw new Refused(Problem.NO_FILE, path.toString());
        }
        if (Files.isDirectory(path)) {
            return folder(path, user, password);
        }
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        String full = path.toAbsolutePath().toString().replace('\\', '/');
        if (name.endsWith(".mv.db")) {
            return new ScoutAddress("jdbc:h2:file:" + full.substring(0, full.length() - ".mv.db".length())
                + ";IFEXISTS=TRUE;ACCESS_MODE_DATA=r", user, password);
        }
        if (FileSource.readable(path)) {
            return new ScoutAddress("file:" + full, "", "");
        }
        if (sqlite(path)) {
            return new ScoutAddress("jdbc:sqlite:" + full, "", "");
        }
        throw new Refused(Problem.NOT_RECOGNIZED, path.getFileName().toString());
    }

    private static ScoutAddress folder(Path folder, String user, String password) {
        List<Path> found;
        try (Stream<Path> files = Files.walk(folder, 3)) {
            found = files.filter(Files::isRegularFile)
                .filter(file -> file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mv.db") || sqlite(file))
                .limit(20).toList();
        } catch (IOException error) {
            throw new Refused(Problem.OTHER, error.getClass().getSimpleName());
        }
        if (found.isEmpty()) {
            // Базы нет: читаем сами файлы (YAML по игроку, JSON, CSV).
            try (Stream<Path> files = Files.walk(folder, 2)) {
                if (files.anyMatch(file -> Files.isRegularFile(file) && FileSource.readable(file))) {
                    return new ScoutAddress("file:" + folder.toAbsolutePath().toString().replace('\\', '/'), "", "");
                }
            } catch (IOException error) {
                throw new Refused(Problem.OTHER, error.getClass().getSimpleName());
            }
            throw new Refused(Problem.NO_DATABASE_IN_FOLDER, "");
        }
        if (found.size() > 1) {
            throw new Refused(Problem.SEVERAL_DATABASES, String.join(", ", found.stream().map(Path::toString).toList()));
        }
        return file(found.get(0), user, password);
    }

    /** SQLite узнаётся по первым байтам, а не по расширению. */
    private static boolean sqlite(Path file) {
        try (var input = Files.newInputStream(file)) {
            return new String(input.readNBytes(15), StandardCharsets.US_ASCII).equals("SQLite format 3");
        } catch (IOException unreadable) {
            return false;
        }
    }
}
