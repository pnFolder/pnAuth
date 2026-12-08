package ru.privatenull.pnauth.verification.discord;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.files.MessengersFile;
import ru.privatenull.pnauth.verification.discord.DiscordChannelLink.Verdict;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DiscordChannelLinkTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    private static ObjectNode message(String channel, String content, boolean bot, String... roles) {
        ObjectNode message = JSON.createObjectNode().put("id", "m1").put("guild_id", "5")
            .put("channel_id", channel).put("content", content);
        message.putObject("author").put("id", "123").put("username", "alex").put("bot", bot);
        var list = message.putObject("member").putArray("roles");
        for (String role : roles) {
            list.add(role);
        }
        return message;
    }

    @Test
    void takesTheCodeFromTheLinkChannelOnly() {
        var result = DiscordChannelLink.read(message("77", "мой код ABC123", false), "77", List.of(), "999");
        assertEquals(Verdict.LINK, result.verdict());
        assertEquals("ABC123", result.code());
        assertEquals("alex", result.username());
        assertEquals(Verdict.IGNORE, DiscordChannelLink.read(message("88", "ABC123", false), "77", List.of(), "999").verdict());
        assertEquals(Verdict.IGNORE, DiscordChannelLink.read(message("77", "ABC123", false), "", List.of(), "999").verdict(),
            "канал не задан — привязка через канал выключена");
    }

    @Test
    void ignoresBotsChatterAndDirectMessages() {
        assertEquals(Verdict.IGNORE, DiscordChannelLink.read(message("77", "ABC123", true), "77", List.of(), "999").verdict());
        assertEquals(Verdict.IGNORE, DiscordChannelLink.read(message("77", "привет всем", false), "77", List.of(), "999").verdict());
        ObjectNode direct = message("77", "ABC123", false);
        direct.remove("guild_id");
        assertEquals(Verdict.IGNORE, DiscordChannelLink.read(direct, "77", List.of(), "999").verdict());
    }

    @Test
    void roleIsRequiredOnlyWhenConfigured() {
        List<String> need = List.of("r1", "r2");
        assertEquals(Verdict.NO_ROLE, DiscordChannelLink.read(message("77", "ABC123", false, "r9"), "77", need, "999").verdict());
        assertEquals(Verdict.NO_ROLE, DiscordChannelLink.read(message("77", "ABC123", false), "77", need, "999").verdict());
        assertEquals(Verdict.LINK, DiscordChannelLink.read(message("77", "ABC123", false, "r9", "r2"), "77", need, "999").verdict());
    }

    @Test
    void settingsReachTheBotConfig() {
        MessengersFile files = new MessengersFile();
        files.DISCORD.LINK_CHANNEL = "77";
        files.DISCORD.LINK_ROLES = List.of("r1");
        files.DISCORD.HELP_URL = "https://example.com/help";
        files.DISCORD.DELETE_CODE_MESSAGE = false;
        DiscordConfig config = DiscordConfig.of(files.DISCORD, DiscordConfig.defaultTexts("ru"));
        assertEquals("77", config.linkChannel);
        assertEquals(List.of("r1"), config.linkRoles);
        assertEquals("https://example.com/help", config.helpUrl);
        assertEquals(false, config.deleteCodeMessage);
    }
}
