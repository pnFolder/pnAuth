package ru.privatenull.pnauth.hub.service;

import ru.privatenull.pnauth.hub.client.wire.HubEventBatch;
import ru.privatenull.pnauth.hub.client.wire.HubEventWire;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

public class HubEventBroker {
    private static final List<String> SENSITIVE = List.of("password", "secret", "token", "recovery", "credential", "hash");

    private final int capacity;
    private final AtomicLong sequence = new AtomicLong();
    private final ArrayDeque<HubEventWire> events = new ArrayDeque<>();
    private final Object monitor = new Object();

    public HubEventBroker() {
        this(100_000);
    }

    public HubEventBroker(int capacity) {
        this.capacity = capacity;
    }

    public long publish(HubEventWire value) {
        rejectSensitive(value.attributes);
        synchronized (monitor) {
            long next = sequence.incrementAndGet();
            HubEventWire stored = HubEventWire.from(value.event(), next);
            events.addLast(stored);
            while (events.size() > capacity) {
                events.removeFirst();
            }
            monitor.notifyAll();
            return next;
        }
    }

    public HubEventBatch poll(long after) {
        return poll(after, 20_000L);
    }

    public HubEventBatch poll(long after, long waitMillis) {
        synchronized (monitor) {
            boolean hasNew = false;
            for (HubEventWire wire : events) {
                if (wire.sequence > after) {
                    hasNew = true;
                    break;
                }
            }
            if (!hasNew) {
                long clampedWait = Math.max(0L, Math.min(25_000L, waitMillis));
                try {
                    monitor.wait(clampedWait);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
            List<HubEventWire> selected = new ArrayList<>();
            for (HubEventWire wire : events) {
                if (wire.sequence > after) {
                    selected.add(wire);
                    if (selected.size() >= 500) {
                        break;
                    }
                }
            }
            HubEventBatch batch = new HubEventBatch();
            batch.events = selected;
            batch.lastSequence = selected.isEmpty()
                    ? Math.max(after, sequence.get())
                    : selected.get(selected.size() - 1).sequence;
            return batch;
        }
    }

    private static void rejectSensitive(Map<String, String> attributes) {
        if (attributes == null || attributes.isEmpty()) {
            return;
        }
        for (String key : attributes.keySet()) {
            String lowerKey = key.toLowerCase(Locale.ROOT);
            for (String sensitive : SENSITIVE) {
                if (lowerKey.contains(sensitive)) {
                    throw new IllegalArgumentException("Sensitive attributes are forbidden in Hub events");
                }
            }
        }
    }
}
