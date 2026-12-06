package ru.privatenull.pnauth.flow;

import ru.privatenull.pnauth.storage.AuthRepository;

import java.util.Map;
import java.util.Optional;

/** Где лежат отметки «ник занят»: в общей базе или в Hub. Занять ник нужно одним действием. */
public interface PresenceStore {
    Optional<String> find(String namespace, String owner, String key, long now);

    /** Все живые записи владельца: ключ → значение. */
    Map<String, String> entries(String namespace, String owner, long now);

    /** Занимает свободную или свою запись; возвращает того, кто её держит после этого. */
    String claim(String namespace, String owner, String key, String value, long expiresAt, long now);

    void release(String namespace, String owner, String key, String value, long now);

    static PresenceStore of(AuthRepository repository) {
        return new PresenceStore() {
            @Override
            public Optional<String> find(String namespace, String owner, String key, long now) {
                return repository.findAddonData(namespace, owner, key, now);
            }

            @Override
            public Map<String, String> entries(String namespace, String owner, long now) {
                return repository.findAddonEntries(namespace, owner, now);
            }

            @Override
            public String claim(String namespace, String owner, String key, String value, long expiresAt, long now) {
                return repository.claimAddonData(namespace, owner, key, value, expiresAt, now);
            }

            @Override
            public void release(String namespace, String owner, String key, String value, long now) {
                repository.releaseAddonData(namespace, owner, key, value, now);
            }
        };
    }
}
