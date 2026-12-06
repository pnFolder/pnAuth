package ru.privatenull.pnauth.flow;

import ru.privatenull.pnauth.config.files.MainFile;
import ru.privatenull.pnauth.config.Config;
import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.events.listener.EventSubscription;
import ru.privatenull.pnauth.event.PasswordChangedEvent;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.event.UserRegisteredEvent;
import ru.privatenull.pnauth.message.DisplayFormats;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.zip.GZIPOutputStream;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Журналы в {@code logs/}: регистрации, входы и смены пароля. Строка: дата, ник, UUID и подробности.
 * Большой файл сжимается в {@code имя-дата.log.gz}, и начинается новый.
 */
public final class AuthJournal implements AutoCloseable {
    public static final String REGISTRATIONS = "registrations.log";
    public static final String LOGINS = "logins.log";
    public static final String PASSWORDS = "password-changes.log";
    public static final String SECURITY = "security.log";

    private static final DateTimeFormatter ARCHIVE = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss").withZone(ZoneId.systemDefault());

    private final Path folder;
    private final MainFile.Logs settings = Config.MAIN.LOGS;
    private final DisplayFormats formats;
    private final Executor executor;
    private final Consumer<String> console;
    private final Function<UUID, String> ipOf;
    private final List<EventSubscription> subscriptions = new ArrayList<>();
    private final Object lock = new Object();

    public AuthJournal(EventScope events, Path dataFolder, DisplayFormats formats,
                       Executor executor, Consumer<String> console, Function<UUID, String> ipOf) {
        this.folder = dataFolder.resolve(this.settings.folder());
        this.formats = formats != null ? formats : DisplayFormats.defaults("ru");
        this.executor = executor != null ? executor : Runnable::run;
        this.console = console != null ? console : line -> {
        };
        this.ipOf = ipOf != null ? ipOf : id -> "";
        if (this.settings.REGISTRATIONS.any()) {
            subscriptions.add(events.subscribe(UserRegisteredEvent.class, event -> write(this.settings.REGISTRATIONS,
                REGISTRATIONS, () -> "регистрация " + event.username() + " (" + event.uniqueId() + ") IP " + event.ip()
                    + (event.administrative() ? ", админом" : ""))));
        }
        if (this.settings.LOGINS.any()) {
            subscriptions.add(events.subscribe(UserAuthenticatedEvent.class, event -> write(this.settings.LOGINS,
                LOGINS, () -> "вход " + event.username() + " (" + event.uniqueId() + ") IP " + this.ipOf.apply(event.uniqueId())
                    + ", способ " + event.cause().name().toLowerCase(Locale.ROOT))));
        }
        if (this.settings.PASSWORD_CHANGES.any()) {
            subscriptions.add(events.subscribe(PasswordChangedEvent.class, event -> write(this.settings.PASSWORD_CHANGES,
                PASSWORDS, () -> "смена пароля " + event.username() + " (" + event.uniqueId() + ")"
                    + (event.administrative() ? ", админом" : ", игроком"))));
        }
    }

    /** Сбой защиты аккаунта: строка в {@code security.log}. */
    public void security(String text) {
        write(settings.SECURITY, SECURITY, () -> text);
    }

    /** Текст собирается в фоне: для входа нужен IP из базы. */
    private void write(MainFile.LogPart part, String file, Supplier<String> text) {
        Instant time = Instant.now();
        executor.execute(() -> {
            String line = "[" + formats.date(time) + "] " + text.get();
            if (part.CONSOLE) {
                console.accept(line);
            }
            if (part.FILE) {
                append(file, line);
            }
        });
    }

    void append(String file, String line) {
        synchronized (lock) {
            try {
                Files.createDirectories(folder);
                Path target = folder.resolve(file);
                if (Files.exists(target) && Files.size(target) >= settings.rotateBytes()) {
                    archive(target);
                }
                Files.writeString(target, line + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException error) {
                console.accept("Не удалось записать журнал " + file + ": " + error.getMessage());
            }
        }
    }

    private void archive(Path target) throws IOException {
        String name = target.getFileName().toString().replaceFirst("\\.log$", "");
        Path archive = folder.resolve(name + "-" + ARCHIVE.format(Instant.now()) + ".log.gz");
        try (InputStream in = Files.newInputStream(target);
             OutputStream out = new GZIPOutputStream(Files.newOutputStream(archive))) {
            in.transferTo(out);
        }
        Files.delete(target);
    }

    @Override
    public void close() {
        subscriptions.forEach(EventSubscription::close);
    }
}
