package ru.privatenull.pnauth.dialog.model;

import java.lang.reflect.Array;
import java.util.Map;
import java.util.Optional;

/** Values submitted by a player through a dialog. */
public record DialogResponse(String action, Map<String, Object> values, boolean closed) {
    /**
     * Returns a textual form value. Minecraft may encode text containing only a number or a
     * boolean as a scalar NBT tag, so transports expose those scalar values as their exact text.
     */
    public Optional<String> string(String id) {
        return scalarText(values.get(id));
    }

    public Optional<Boolean> bool(String id) {
        Object value = values.get(id);
        if (value instanceof Boolean b) {
            return Optional.of(b);
        }
        if (value instanceof Number n) {
            return Optional.of(n.intValue() != 0);
        }
        if (value instanceof String s) {
            if (s.equalsIgnoreCase("true") || s.equals("1")) {
                return Optional.of(true);
            }
            if (s.equalsIgnoreCase("false") || s.equals("0")) {
                return Optional.of(false);
            }
        }
        return Optional.empty();
    }

    public Optional<Number> number(String id) {
        Object value = values.get(id);
        if (value instanceof Number n) {
            return Optional.of(n);
        }
        if (value instanceof String s) {
            try {
                return Optional.of(Double.parseDouble(s));
            } catch (NumberFormatException ignored) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    private static Optional<String> scalarText(Object value) {
        if (value instanceof String s) {
            return Optional.of(s);
        }
        if (value instanceof Number || value instanceof Boolean || value instanceof Character) {
            return Optional.of(value.toString());
        }
        if (value instanceof Map<?, ?> map) {
            String[] preferredKeys = {"value", "text", "input", "data", "contents", "result"};
            for (String preferredKey : preferredKeys) {
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    Object k = entry.getKey();
                    if (k != null && preferredKey.equalsIgnoreCase(k.toString())) {
                        Optional<String> preferred = scalarText(entry.getValue());
                        if (preferred.isPresent()) {
                            return preferred;
                        }
                    }
                }
            }
            String candidate = null;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = String.valueOf(entry.getKey());
                if (key.equalsIgnoreCase("type") || key.equalsIgnoreCase("kind")
                        || key.equalsIgnoreCase("id") || key.equalsIgnoreCase("codec")
                        || key.equalsIgnoreCase("serializer")) {
                    continue;
                }
                Optional<String> preferred = scalarText(entry.getValue());
                if (preferred.isPresent()) {
                    candidate = betterTextCandidate(candidate, preferred.get());
                }
            }
            return Optional.ofNullable(candidate);
        }
        if (value instanceof Iterable<?> iterable) {
            String candidate = null;
            for (Object entry : iterable) {
                Optional<String> preferred = scalarText(entry);
                if (preferred.isPresent()) {
                    candidate = betterTextCandidate(candidate, preferred.get());
                }
            }
            return Optional.ofNullable(candidate);
        }
        if (value != null && value.getClass().isArray()) {
            int length = Array.getLength(value);
            String candidate = null;
            for (int index = 0; index < length; index++) {
                Optional<String> preferred = scalarText(Array.get(value, index));
                if (preferred.isPresent()) {
                    candidate = betterTextCandidate(candidate, preferred.get());
                }
            }
            return Optional.ofNullable(candidate);
        }
        return Optional.empty();
    }

    private static String betterTextCandidate(String current, String candidate) {
        if (current == null) {
            return candidate;
        }
        if (current.isBlank() && !candidate.isBlank()) {
            return candidate;
        }
        if (looksLikeMetadata(current) && !looksLikeMetadata(candidate)) {
            return candidate;
        }
        if (looksLikeMetadata(current) == looksLikeMetadata(candidate) && candidate.length() > current.length()) {
            return candidate;
        }
        return current;
    }

    private static boolean looksLikeMetadata(String value) {
        return value.startsWith("minecraft:") || value.startsWith("pnauth:")
                || value.equalsIgnoreCase("string") || value.equalsIgnoreCase("text");
    }
}
