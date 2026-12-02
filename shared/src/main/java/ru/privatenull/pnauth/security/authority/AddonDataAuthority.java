package ru.privatenull.pnauth.security.authority;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletionStage;

/** External addon storage provider used when proxies delegate persistence to a central Hub. */
public interface AddonDataAuthority {
    CompletionStage<Optional<String>> get(String namespace, String owner, String key);

    CompletionStage<Map<String, String>> entries(String namespace, String owner);

    CompletionStage<Void> put(String namespace, String owner, String key, String value, Duration ttl);

    CompletionStage<Boolean> delete(String namespace, String owner, String key);
}
