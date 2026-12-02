package ru.privatenull.pnauth.storage;

/** Shared validation bounds for addon storage namespaces, owners, and keys. */
public final class AddonDataKeys {
    public static final int MAX_NAMESPACE_LENGTH = 64;
    public static final int MAX_OWNER_LENGTH = 128;
    public static final int MAX_KEY_LENGTH = 128;

    private AddonDataKeys() {
    }

    public static String requireNamespace(String namespace) {
        return requireBounded(namespace, "namespace", MAX_NAMESPACE_LENGTH, false);
    }

    public static String requireOwner(String owner) {
        return requireBounded(owner != null ? owner : "", "owner", MAX_OWNER_LENGTH, true);
    }

    public static String requireKey(String key) {
        return requireBounded(key, "key", MAX_KEY_LENGTH, false);
    }

    public static String requireBounded(String value, String field, int maxLength, boolean allowEmpty) {
        if (value == null) {
            throw new IllegalArgumentException(field + " must not be null");
        }
        String trimmed = value.trim();
        if (!allowEmpty && trimmed.isEmpty()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(field + " exceeds maximum length of " + maxLength);
        }
        return trimmed;
    }
}
