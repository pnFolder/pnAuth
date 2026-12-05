package ru.privatenull.pnauth.hub;

import ru.privatenull.pnauth.config.files.SecurityFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.cluster.ClusterEvent;
import ru.privatenull.pnauth.hub.bot.HubBots;
import ru.privatenull.pnauth.hub.config.HubConfig;
import ru.privatenull.pnauth.hub.http.HubHttpServer;
import ru.privatenull.pnauth.hub.service.HubCredentialService;
import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;
import ru.privatenull.pnauth.verification.bot.BotNetwork;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HubBotsTest {
    @Test
    void createsSettingsAndTalksToTheProxyOfThePlayer(@TempDir Path dir) throws Exception {
        String url = "jdbc:sqlite:" + dir.resolve("hub.db");
        HubConfig.Runtime runtime = new HubConfig.Runtime("127.0.0.1", 0, 65_536, 30, 600, url, "", "",
            Map.of("proxy-1", "s".repeat(32)));
        try (JdbcAuthRepository repository = new JdbcAuthRepository(url, "", "")) {
            TotpService totp = new TotpService(repository, TotpKeyStore.loadOrCreate(dir.resolve("totp.key")));
            try (HubHttpServer server = new HubHttpServer(runtime,
                     new HubCredentialService(repository, totp, SecurityFile.plain()));
                 HubBots bots = new HubBots(dir.resolve("pnauth"), repository, totp, server,
                     (level, message, failure, fields) -> {
                     })) {
                assertTrue(Files.exists(dir.resolve("pnauth/messengers/telegram.yml")));
                List<ClusterEvent> sent = new CopyOnWriteArrayList<>();
                server.events().subscribe(sent::add);
                UUID player = UUID.randomUUID();
                assertFalse(bots.players().send(player, "hi"));
                long now = System.currentTimeMillis();
                repository.putAddonData(BotNetwork.PLAYERS, player.toString(), BotNetwork.KEY, "proxy-1",
                    now + 60_000, now);
                assertTrue(bots.players().online(player));
                assertTrue(bots.players().kick(player, "bye"));
                for (int i = 0; i < 100 && sent.isEmpty(); i++) {
                    Thread.sleep(50);
                }
                assertEquals("proxy-1", sent.get(0).targetNode());
                assertEquals("kick", sent.get(0).attributes().get("op"));
            }
        }
    }
}
