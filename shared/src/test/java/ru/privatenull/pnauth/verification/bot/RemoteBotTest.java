package ru.privatenull.pnauth.verification.bot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.event.AuthEvents;
import ru.privatenull.pnauth.config.settings.AuthSettings;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** /link на прокси, когда бот в Hub. */
class RemoteBotTest {
    @Test
    void issuesACodeTheHubCanConsumeAndSendsDecisions(@TempDir Path dir) throws Exception {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "");
             AuthService auth = new AuthService(repository, AuthSettings.defaults(),
                 AuthEvents.authEvents())) {
            List<String> sent = new ArrayList<>();
            RemoteBot bot = new RemoteBot("telegram", auth.verification(), (id, values) -> sent.add(values.get("op")));
            assertFalse(bot.ready());
            bot.update("Telegram\nОткрыть\nhttps://t.me/b?start=" + RemoteBot.CODE + "\n7");
            assertTrue(bot.ready());
            UUID player = UUID.randomUUID();
            String code = bot.issueCode(player).get(5, TimeUnit.SECONDS);
            assertEquals(code, bot.issueCode(player).get(5, TimeUnit.SECONDS));
            assertTrue(bot.openUrl(code).endsWith("start=" + code));
            assertEquals(player, auth.verification().consumeLinkCode(code).get(5, TimeUnit.SECONDS)
                .orElseThrow().uniqueId());

            assertFalse(bot.accept(player).get(), "подтверждать нечего");
            bot.pending(player, "@someone");
            assertEquals("@someone", bot.pendingAccount(player));
            assertTrue(bot.accept(player).get());
            bot.pending(player, "@someone");
            bot.pending(player, "");
            assertFalse(bot.deny(player));
            assertEquals(List.of("accept"), sent);
        }
    }
}
