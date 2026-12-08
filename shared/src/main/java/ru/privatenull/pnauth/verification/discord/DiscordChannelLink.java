package ru.privatenull.pnauth.verification.discord;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;
import java.util.regex.Pattern;

/** Разбор сообщения в канале привязки: чьё оно, есть ли в нём код и хватает ли роли. */
final class DiscordChannelLink {
    private static final Pattern CODE = Pattern.compile("[A-Za-z0-9]{6}");

    enum Verdict {
        /** Не про привязку: другой канал, бот, нет кода. */
        IGNORE,
        /** Код есть, но нужной роли нет. */
        NO_ROLE,
        /** Можно привязывать. */
        LINK
    }

    record Result(Verdict verdict, String userId, String username, String code) {
        static final Result IGNORED = new Result(Verdict.IGNORE, "", "", "");
    }

    private DiscordChannelLink() {
    }

    /**
     * @param roles id ролей, любой из которых достаточно; пусто — роль не нужна
     */
    static Result read(JsonNode message, String linkChannel, List<String> roles, String botId) {
        if (linkChannel == null || linkChannel.isBlank() || !message.hasNonNull("guild_id")
            || !linkChannel.trim().equals(message.path("channel_id").asText())) {
            return Result.IGNORED;
        }
        JsonNode author = message.path("author");
        String userId = author.path("id").asText();
        if (author.path("bot").asBoolean(false) || userId.isEmpty() || userId.equals(botId)) {
            return Result.IGNORED;
        }
        String[] words = message.path("content").asText("").trim().split("\s+");
        String code = words[words.length - 1];
        if (!CODE.matcher(code).matches()) {
            return Result.IGNORED;
        }
        String name = author.path("username").asText("discord");
        if (roles != null && !roles.isEmpty() && !hasAny(message.path("member").path("roles"), roles)) {
            return new Result(Verdict.NO_ROLE, userId, name, code);
        }
        return new Result(Verdict.LINK, userId, name, code);
    }

    private static boolean hasAny(JsonNode memberRoles, List<String> wanted) {
        for (JsonNode role : memberRoles) {
            if (wanted.stream().anyMatch(id -> id != null && id.trim().equals(role.asText()))) {
                return true;
            }
        }
        return false;
    }
}
