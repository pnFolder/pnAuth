package ru.privatenull.pnauth.hub.config;

import net.elytrium.serializer.SerializerConfig;
import net.elytrium.serializer.annotations.Comment;
import net.elytrium.serializer.annotations.CommentValue;
import net.elytrium.serializer.annotations.Transient;
import net.elytrium.serializer.language.object.YamlSerializable;
import ru.privatenull.pnauth.config.SecretResolver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

public class HubConfig extends YamlSerializable {
    @Transient
    private static final SerializerConfig SERIALIZER = new SerializerConfig.Builder().setCommentValueIndent(1).build();

    @Transient
    private static final Pattern CLIENT_ID_PATTERN = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    @Comment(@CommentValue("Версия схемы pnAuth Hub. Обновляется автоматически."))
    public int configVersion = 1;

    public Server server = new Server();

    public Database database = new Database();

    @Comment({
            @CommentValue("Клиенты Hub: ключ — client-id узла, значение — секрет минимум из 32 символов."),
            @CommentValue("Рекомендуемый формат значения: ${ENV:PNAUTH_CLIENT_PROXY_1}.")
    })
    public Map<String, String> clients = defaultClients();

    public HubConfig(Path path) {
        super(path, SERIALIZER);
    }

    private static Map<String, String> defaultClients() {
        Map<String, String> defaults = new LinkedHashMap<>();
        defaults.put("proxy-1", "${ENV:PNAUTH_CLIENT_PROXY_1}");
        return defaults;
    }

    public static class Server {
        @Comment(@CommentValue("Локальный адрес Hub. Для production оставьте loopback и поставьте HTTPS reverse proxy."))
        public String host = "127.0.0.1";

        @Comment(@CommentValue("Локальный порт HTTP API Hub."))
        public int port = 8780;

        @Comment(@CommentValue("Максимальный размер JSON-запроса в байтах."))
        public int maxRequestBytes = 16_384;

        @Comment(@CommentValue("Допустимое расхождение часов подписанного запроса, в секундах."))
        public int timestampToleranceSeconds = 30;

        @Comment(@CommentValue("Максимум запросов с паролем или кодом от одного прокси за минуту (на игрока — 30)."))
        public int requestsPerMinute = 3000;
    }

    public static class Database {
        @Comment(@CommentValue("JDBC URL центральной базы Hub. Для production используйте PostgreSQL/MariaDB/MySQL."))
        public String url = "jdbc:sqlite:pnauth-hub.db";

        @Comment(@CommentValue("Пользователь SQL-базы или ссылка ${ENV:PNAUTH_HUB_DB_USER}."))
        public String username = "";

        @Comment(@CommentValue("Пароль SQL-базы или ссылка ${ENV:PNAUTH_HUB_DB_PASSWORD}."))
        public String password = "";
    }

    public Runtime validated() {
        if (server.host == null || server.host.isBlank() || server.port < 1 || server.port > 65535) {
            throw new IllegalArgumentException("Некорректный server.host/server.port");
        }
        if (server.maxRequestBytes < 1024 || server.maxRequestBytes > 1_048_576) {
            throw new IllegalArgumentException("Некорректный server.max-request-bytes");
        }
        if (server.timestampToleranceSeconds < 5 || server.timestampToleranceSeconds > 300) {
            throw new IllegalArgumentException("Некорректный timestamp tolerance");
        }
        if (server.requestsPerMinute <= 0) {
            throw new IllegalArgumentException("Некорректный requests-per-minute");
        }
        Map<String, String> resolvedClients = new LinkedHashMap<>();
        if (clients != null) {
            for (Map.Entry<String, String> entry : clients.entrySet()) {
                resolvedClients.put(entry.getKey(), SecretResolver.resolve(entry.getValue()));
            }
        }
        if (resolvedClients.isEmpty()) {
            throw new IllegalArgumentException("Нужен хотя бы один Hub client");
        }
        for (Map.Entry<String, String> entry : resolvedClients.entrySet()) {
            String id = entry.getKey();
            String secret = entry.getValue();
            if (id == null || !CLIENT_ID_PATTERN.matcher(id).matches() || secret.length() < 32) {
                throw new IllegalArgumentException("Client ID некорректен или client secret короче 32 символов");
            }
        }
        return new Runtime(
                server.host,
                server.port,
                server.maxRequestBytes,
                server.timestampToleranceSeconds,
                server.requestsPerMinute,
                database.url,
                SecretResolver.resolve(database.username),
                SecretResolver.resolve(database.password),
                Collections.unmodifiableMap(resolvedClients)
        );
    }

    public record Runtime(
            String host,
            int port,
            int maxRequestBytes,
            int timestampToleranceSeconds,
            int requestsPerMinute,
            String databaseUrl,
            String databaseUsername,
            String databasePassword,
            Map<String, String> clients
    ) {
    }

    public static Runtime loadRuntime(Path path) throws IOException {
        Path parent = path.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        HubConfig config = new HubConfig(path);
        if (Files.notExists(path)) {
            config.save();
        } else {
            config.reload();
        }
        return config.validated();
    }
}
