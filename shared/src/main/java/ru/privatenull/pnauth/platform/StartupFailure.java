package ru.privatenull.pnauth.platform;

import org.pnfolder.pnlibrary.api.chat.style.ChatTone;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.api.plugin.metadata.PluginMessages;
import ru.privatenull.pnauth.config.ConfigErrorNotice;
import ru.privatenull.pnauth.config.settings.CommandSettings;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Неудачный запуск: проверки до включения и понятный отчёт в консоль.
 * <p>pnAuth включается целиком или никак; пока он не включён, игроков на сервер не пускают.
 */
public final class StartupFailure {
    /** Текст отказа игроку, пока авторизация не работает. */
    public static final String PLAYER_MESSAGE =
        "Авторизация на сервере сейчас не работает.\nСообщите администрации и зайдите позже.";

    /** Другие плагины авторизации: вдвоём они перехватывают друг у друга игроков и команды. */
    private static final List<String> RIVALS = List.of(
        "limboauth", "nlogin", "authme", "AuthMe", "authmevelocity", "AuthMeBungee",
        "librelogin", "LibreLogin", "librepremium", "LibrePremium", "jpremium", "JPremium", "nLogin");

    /** Причина, которую понимает владелец сервера: что случилось и что сделать. */
    public static final class Problem extends IllegalStateException {
        private final String hint;

        public Problem(String message, String hint) {
            super(message);
            this.hint = hint;
        }
    }

    private StartupFailure() {
    }

    /**
     * Проверяет до запуска базы, Limbo и ботов, что pnAuth никто не мешает.
     *
     * @param installed есть ли плагин с таким id
     * @param taken     занята ли команда с таким именем
     */
    public static void preflight(CommandSettings commands, Predicate<String> installed, Predicate<String> taken) {
        Set<String> rivals = new LinkedHashSet<>();
        for (String id : RIVALS) {
            if (installed.test(id)) {
                rivals.add(id);
            }
        }
        if (!rivals.isEmpty()) {
            throw new Problem("Установлен ещё один плагин авторизации: " + String.join(", ", rivals) + ".",
                "Уберите его из папки plugins (или уберите pnAuth) и перезапустите. Два плагина входа вместе не работают.");
        }
        List<String> busy = new ArrayList<>();
        for (String name : commandNames(commands)) {
            if (taken.test(name)) {
                busy.add("/" + name);
            }
        }
        if (!busy.isEmpty()) {
            throw new Problem("Команды уже заняты другим плагином: " + String.join(", ", busy) + ".",
                "Уберите тот плагин либо переименуйте команды в pnauth/commands.yml (aliases, shortcuts) и перезапустите.");
        }
    }

    /** Все имена, которые pnAuth займёт: включённые команды, их другие имена и ярлыки. */
    static Set<String> commandNames(CommandSettings settings) {
        Set<String> names = new LinkedHashSet<>();
        for (String name : CommandSettings.NAMES) {
            CommandSettings.Command command = settings.command(name);
            if (command.enabled() || "auth".equals(name)) {
                names.add(name);
                names.addAll(command.aliases());
            }
        }
        settings.shortcuts().forEach((shortcut, target) -> {
            if (settings.canonical(target.split("\\s+")[0]).isPresent()) {
                names.add(shortcut);
            }
        });
        return names;
    }

    /** Карточка в консоль; полный след ошибки уходит в файл, чтобы не заливать им консоль. */
    public static void report(PluginMessages messages, PnLogger logger, Path dataFolder, Throwable error) {
        String problem;
        String hint;
        if (error instanceof Problem known) {
            problem = known.getMessage();
            hint = known.hint;
        } else if (error instanceof IOException) {
            var summary = ConfigErrorNotice.summarize(error,
                "Проверьте config.yml и файлы рядом с ним, исправьте и перезапустите.");
            problem = summary.problem();
            hint = summary.hint();
        } else {
            problem = deepest(error);
            hint = "Исправьте причину и перезапустите. Если непонятно, пришлите разработчику файл с подробностями.";
        }
        Path details = write(dataFolder, error);
        List<String> status = List.of(
            "pnAuth выключен: команды, боты и Limbo не запущены.",
            "Игроков на сервер не пускают, чтобы никто не вошёл без пароля.");
        try {
            var card = messages.card(ChatTone.FAILURE, "PNAUTH НЕ ЗАПУСТИЛСЯ")
                .solid()
                .owner("x.x", "авторизация не работает")
                .blank()
                .section("Что случилось", List.of(problem))
                .blank()
                .section("Как исправить", List.of(hint))
                .blank()
                .section("Что сейчас", status);
            if (details != null) {
                card = card.blank().detail("Подробности", details.toString());
            }
            card.send();
        } catch (Throwable noCard) {
            if (logger != null) {
                logger.warning("pnAuth не запустился. " + problem + " " + hint + " " + String.join(" ", status));
            }
        }
    }

    private static String deepest(Throwable error) {
        Throwable cause = error;
        for (int depth = 0; depth < 10 && cause.getCause() != null; depth++) {
            cause = cause.getCause();
        }
        String message = cause.getMessage();
        String type = cause.getClass().getSimpleName();
        return message == null || message.isBlank() ? type
            : message.toLowerCase(Locale.ROOT).contains(type.toLowerCase(Locale.ROOT)) ? message : message + " (" + type + ")";
    }

    private static Path write(Path dataFolder, Throwable error) {
        try {
            Path file = dataFolder.resolve("logs").resolve("startup-error.log");
            Files.createDirectories(file.getParent());
            StringWriter text = new StringWriter();
            text.append(LocalDateTime.now().toString()).append(System.lineSeparator());
            error.printStackTrace(new PrintWriter(text, true));
            Files.writeString(file, text.toString(), StandardCharsets.UTF_8);
            return file;
        } catch (IOException | RuntimeException unwritable) {
            return null;
        }
    }
}
