package ru.privatenull.pnauth.config;

import org.pnfolder.pnlibrary.api.chat.style.ChatTone;
import org.pnfolder.pnlibrary.api.logging.LogLevel;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.api.plugin.metadata.PluginMessages;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Форматирование и вывод ошибок конфигурации и перезагрузки на русском языке. */
public final class ConfigErrorNotice {
    private static final String DEFAULT_CONFIG_HINT = "Проверьте параметры в config.yml и файлах рядом с ним и исправьте ошибку.";
    private static final String YAML_SYNTAX_ERROR =
        "Ошибка синтаксиса YAML в файле конфигурации. Проверьте отступы (только пробелы), двоеточия и незакрытые скобки или кавычки.";

    private ConfigErrorNotice() {
    }

    public record ProblemSummary(String problem, String hint) {
    }

    public static void showStartupError(
        PluginMessages messages,
        PnLogger logger,
        Path configFile,
        Throwable error,
        String stopStatus
    ) {
        ProblemSummary summary = summarize(error, DEFAULT_CONFIG_HINT);
        if (logger != null) {
            logger.with("component", "config").record(LogLevel.CRITICAL, summary.problem(), error);
        }
        messages.card(ChatTone.FAILURE, "ОШИБКА КОНФИГУРАЦИИ")
            .solid()
            .owner("x.x", "не удалось загрузить конфигурацию")
            .blank()
            .detail("Файл", displayPath(configFile))
            .blank()
            .section("Что случилось", List.of(summary.problem()))
            .blank()
            .section("Как исправить", List.of(summary.hint()))
            .blank()
            .status(stopStatus)
            .send();
    }

    public static void showReloadError(
        PluginMessages messages,
        PnLogger logger,
        Path configFile,
        String commandHint,
        Throwable error
    ) {
        String defaultHint = "Исправьте ошибку в настройках pnAuth и выполните " + commandHint + ".";
        ProblemSummary summary = summarize(error, defaultHint);
        if (logger != null) {
            logger.with("component", "reload").record(LogLevel.WARNING, summary.problem(), error);
        }
        messages.card(ChatTone.FAILURE, "ОШИБКА ПЕРЕЗАГРУЗКИ")
            .solid()
            .owner("x.x", "конфигурация не применена")
            .blank()
            .detail("Файл", displayPath(configFile))
            .blank()
            .section("Что случилось", List.of(summary.problem()))
            .blank()
            .section("Как исправить", List.of(ensureRetryHint(summary.hint(), commandHint)))
            .blank()
            .status("Активна предыдущая конфигурация — плагин продолжает работу")
            .send();
    }

    public static String cleanErrorMessage(Throwable error) {
        if (error == null) {
            return "Неизвестная ошибка конфигурации.";
        }
        if (isYamlSyntaxFailure(error)) {
            return YAML_SYNTAX_ERROR;
        }
        String raw = error.getMessage();
        if (raw == null || raw.isBlank()) {
            Throwable cause = error.getCause();
            raw = cause != null ? cause.getMessage() : null;
        }
        if (raw == null || raw.isBlank()) {
            return "Не удалось прочитать файл конфигурации.";
        }
        String cleaned = stripPrefixes(raw.trim());
        if (looksLikeYamlParserError(cleaned)) {
            return YAML_SYNTAX_ERROR;
        }
        return cleaned;
    }

    public static ProblemSummary summarize(Throwable error, String fallbackHint) {
        String cleaned = cleanErrorMessage(error);
        String singleLine = cleaned.replace('\r', ' ').replace('\n', ' ').replaceAll("\\s+", " ").trim();
        int split = singleLine.indexOf(". ");
        if (split > 0 && split + 2 < singleLine.length()) {
            String first = singleLine.substring(0, split + 1).trim();
            String rest = singleLine.substring(split + 2).trim();
            if (!rest.isEmpty()) {
                return new ProblemSummary(first, rest);
            }
        }
        return new ProblemSummary(singleLine, fallbackHint);
    }

    private static String stripPrefixes(String message) {
        String current = message;
        while (true) {
            String next = current;
            if (next.startsWith("Invalid pnAuth configuration at ")) {
                int colon = next.indexOf(": ");
                if (colon >= 0) {
                    next = next.substring(colon + 2).trim();
                }
            } else if (next.startsWith("Invalid configuration: ")) {
                int colon = next.indexOf(": ");
                if (colon >= 0) {
                    next = next.substring(colon + 2).trim();
                    if (next.startsWith("config.yml: ")) {
                        next = next.substring("config.yml: ".length()).trim();
                    }
                }
            } else if (next.startsWith("config.yml: ")) {
                next = next.substring("config.yml: ".length()).trim();
            }
            if (next.equals(current)) {
                return current;
            }
            current = next;
        }
    }

    private static boolean isYamlSyntaxFailure(Throwable error) {
        Throwable cursor = error;
        int depth = 0;
        while (cursor != null && depth < 10) {
            String className = cursor.getClass().getName();
            if (className.contains("snakeyaml") && className.endsWith("Exception")
                && !"org.yaml.snakeyaml.error.YAMLException".equals(className) || className.contains("ScannerException")
                || className.contains("ParserException")) {
                return true;
            }
            cursor = cursor.getCause();
            depth++;
        }
        return false;
    }

    private static boolean looksLikeYamlParserError(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        return lower.contains("while parsing") || lower.contains("while scanning")
            || lower.contains("expected '<document") || lower.contains("found unexpected");
    }

    private static String ensureRetryHint(String hint, String commandHint) {
        if (hint.contains(commandHint) || hint.contains("reload")) {
            return hint;
        }
        String base = hint.endsWith(".") ? hint.substring(0, hint.length() - 1) : hint;
        return base + " и выполните " + commandHint + ".";
    }

    private static String displayPath(Path path) {
        return path != null ? path.toString() : "config.yml";
    }
}
