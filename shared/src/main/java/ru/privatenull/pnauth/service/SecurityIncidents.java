package ru.privatenull.pnauth.service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Последние сбои защиты аккаунта: потеря связи с общей базой, возврат связи, двойной вход.
 * Хранится в памяти и попадает в отчёт диагностики pnLibrary; полная история лежит в {@code logs/security.log}.
 */
public final class SecurityIncidents {
    private static final int LIMIT = 50;

    public enum Kind {
        /** Прокси давно не может обновить отметки «ник занят»: ник мог занять другой прокси. */
        LEASE_LOST(true),
        /** Связь вернулась, отметки перепроверены. */
        RECOVERED(true),
        /** Ник занял другой прокси, пока этот не отвечал: игрока на этом прокси выгнали. */
        DUPLICATE(true),
        /** Вернулся давний игрок: более поздний вход с этим ником на этом прокси выгнан. */
        EVICTED(true),
        /** Администратор снял отметку ника вручную. */
        FORCED(false),
        /** Два входа одновременно: второй выгнан сразу. Обычное дело, администратору не пишем. */
        CONFLICT(false);

        private final boolean alerts;

        Kind(boolean alerts) {
            this.alerts = alerts;
        }

        /** Нужно ли сообщить администраторам. */
        public boolean alerts() {
            return alerts;
        }
    }

    public record Incident(long time, Kind kind, String player, String detail) {
        /** Строка для журнала и консоли. */
        public String line() {
            return kind + (player.isEmpty() ? "" : " " + player) + ": " + detail;
        }
    }

    private final ArrayDeque<Incident> recent = new ArrayDeque<>();

    public synchronized void add(Incident incident) {
        if (recent.size() >= LIMIT) {
            recent.removeFirst();
        }
        recent.addLast(incident);
    }

    public synchronized List<Incident> recent() {
        return List.copyOf(recent);
    }

    /** Для отчёта диагностики. */
    public synchronized List<Map<String, Object>> snapshot() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Incident incident : recent) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("time", incident.time());
            entry.put("kind", incident.kind().name());
            entry.put("player", incident.player());
            entry.put("detail", incident.detail());
            result.add(entry);
        }
        return result;
    }
}
