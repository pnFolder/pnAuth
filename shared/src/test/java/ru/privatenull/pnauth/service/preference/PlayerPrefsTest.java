package ru.privatenull.pnauth.service.preference;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.storage.AddonStore;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerPrefsTest {
    private static final class Memory implements AddonStore {
        final Map<String, String> data = new HashMap<>();

        public Optional<String> findAddonData(String namespace, String owner, String key, long now) {
            return Optional.ofNullable(data.get(namespace + "/" + owner + "/" + key));
        }

        public void putAddonData(String namespace, String owner, String key, String value, Long expiresAt, long now) {
            data.put(namespace + "/" + owner + "/" + key, value);
        }

        public boolean deleteAddonData(String namespace, String owner, String key) {
            return data.remove(namespace + "/" + owner + "/" + key) != null;
        }
    }

    @Test
    void noRecordMeansTheConfiguredDefault() {
        Memory store = new Memory();
        UUID player = UUID.randomUUID();
        assertTrue(PlayerPrefs.enabled(store, player, PlayerPrefs.SESSION, true, 0));
        assertFalse(PlayerPrefs.enabled(store, player, PlayerPrefs.SESSION, false, 0));
    }

    @Test
    void ownChoiceBeatsTheDefaultAndStaysPerPlayerAndPerKey() {
        Memory store = new Memory();
        UUID alex = UUID.randomUUID();
        UUID steve = UUID.randomUUID();
        PlayerPrefs.set(store, alex, PlayerPrefs.SESSION, false, 0);
        PlayerPrefs.set(store, steve, PlayerPrefs.NOTICES, true, 0);

        assertFalse(PlayerPrefs.enabled(store, alex, PlayerPrefs.SESSION, true, 0));
        assertTrue(PlayerPrefs.enabled(store, alex, PlayerPrefs.NOTICES, true, 0), "другой ключ не задет");
        assertTrue(PlayerPrefs.enabled(store, steve, PlayerPrefs.SESSION, true, 0), "другой игрок не задет");
        assertTrue(PlayerPrefs.enabled(store, steve, PlayerPrefs.NOTICES, false, 0), "включил сам, хотя по умолчанию выключено");

        PlayerPrefs.set(store, alex, PlayerPrefs.SESSION, true, 0);
        assertTrue(PlayerPrefs.enabled(store, alex, PlayerPrefs.SESSION, false, 0));
    }
}
