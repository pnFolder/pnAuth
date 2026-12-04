package ru.privatenull.pnauth.storage;

import java.util.Optional;

/** Где лежат записи аддонов: своя база или, в режиме HUB, Hub. */
public interface AddonStore {
    Optional<String> findAddonData(String namespace, String owner, String key, long now);

    void putAddonData(String namespace, String owner, String key, String value, Long expiresAt, long now);

    boolean deleteAddonData(String namespace, String owner, String key);
}
