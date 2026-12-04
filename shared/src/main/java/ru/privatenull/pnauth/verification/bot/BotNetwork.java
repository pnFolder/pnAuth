package ru.privatenull.pnauth.verification.bot;

import ru.privatenull.pnauth.storage.AuthRepository;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.HashMap;

/**
 * Кто из прокси что держит: где играет игрок и чей запрос на вход. Бот принимает нажатие на одном прокси,
 * а выполнить его должен тот, где игрок.
 */
public final class BotNetwork {
    public static final String CHANNEL = "pnauth:bot";
    public static final String PLAYERS = "pnauth-where";
    private static final String REQUESTS = "pnauth-requests";
    public static final String KEY = "node";

    /** Отправка сообщения другому прокси. */
    public interface Publisher {
        void publish(String targetNode, UUID playerId, Map<String, String> payload);
    }

    private final AuthRepository repository;
    private final String node;
    private final Publisher publisher;
    private final Clock clock;

    public BotNetwork(AuthRepository repository, String node, Publisher publisher, Clock clock) {
        this.repository = repository;
        this.node = node;
        this.publisher = publisher;
        this.clock = clock;
    }

    public String node() {
        return node;
    }

    public void joined(UUID playerId) {
        put(PLAYERS, playerId, Duration.ofDays(1));
    }

    public void left(UUID playerId) {
        remove(PLAYERS, playerId);
    }

    public void requested(UUID requestId, Duration keep) {
        put(REQUESTS, requestId, keep);
    }

    public void finished(UUID requestId) {
        remove(REQUESTS, requestId);
    }

    /** Другой прокси, на котором играет игрок. */
    public Optional<String> playerNode(UUID playerId) {
        return other(PLAYERS, playerId);
    }

    /** Другой прокси, ждущий ответа на этот запрос. */
    public Optional<String> requestNode(UUID requestId) {
        return other(REQUESTS, requestId);
    }

    public void forward(String targetNode, String bot, String operation, UUID playerId, Map<String, String> values) {
        Map<String, String> payload = new HashMap<>(values);
        payload.put("bot", bot);
        payload.put("op", operation);
        publisher.publish(targetNode, playerId, payload);
    }

    private Optional<String> other(String namespace, UUID id) {
        try {
            return repository.findAddonData(namespace, id.toString(), KEY, clock.millis())
                .filter(holder -> !holder.equals(node));
        } catch (RuntimeException databaseDown) {
            return Optional.empty();
        }
    }

    private void put(String namespace, UUID id, Duration keep) {
        try {
            long now = clock.millis();
            repository.putAddonData(namespace, id.toString(), KEY, node, now + keep.toMillis(), now);
        } catch (RuntimeException databaseDown) {
            // Пересылка не сработает, остальное работает.
        }
    }

    private void remove(String namespace, UUID id) {
        try {
            long now = clock.millis();
            repository.releaseAddonData(namespace, id.toString(), KEY, node, now);
        } catch (RuntimeException databaseDown) {
            // Погаснет само.
        }
    }
}
