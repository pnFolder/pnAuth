package ru.privatenull.pnauth.event;

import org.junit.jupiter.api.Test;
import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.events.listener.EventPriority;
import org.pnfolder.pnlibrary.api.plugin.PluginId;
import org.pnfolder.pnlibrary.core.events.EventDispatcher;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.config.settings.AuthSettings;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.storage.AuthRepository;

import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

class LibraryAuthEventsTest {
    @Test
    void publishesToTheRegisteredModuleScopeAndHonorsItsDenial() {
        EventDispatcher events = new EventDispatcher((listener, event, failure) -> {
            throw new AssertionError(failure);
        });
        EventScope scope = events.scope(PluginId.of("pnauth@auth"));
        AtomicBoolean created = new AtomicBoolean(false);
        AuthRepository repository = (AuthRepository) Proxy.newProxyInstance(
                AuthRepository.class.getClassLoader(),
                new Class<?>[]{AuthRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findByUniqueId", "findByUsername" -> Optional.empty();
                    case "create" -> {
                        created.set(true);
                        yield true;
                    }
                    default -> null;
                }
        );
        AuthService service = new AuthService(repository, new AuthSettings(4, 64, 3, Duration.ofMinutes(1), 10000), scope);
        List<String> joined = new ArrayList<>();
        scope.subscribe(UserJoinedEvent.class, event -> joined.add(event.username()));
        scope.subscribe(PreAuthOperationEvent.class, EventPriority.HIGHEST, event -> event.cancel("Blocked by library listener"));
        try {
            assertSame(scope, service.events());
            UUID player = UUID.randomUUID();
            service.onJoin(player, "Example").join();
            assertEquals(List.of("Example"), joined);
            assertEquals(AuthResult.OPERATION_DENIED, service.register(player, "Example", "password123", "password123").join());
            assertFalse(created.get());
        } finally {
            service.close();
            events.close();
        }
    }
}
