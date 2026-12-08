package ru.privatenull.pnauth.limbo.paper;

import com.fasterxml.jackson.databind.JsonNode;
import ru.privatenull.pnauth.limbo.process.Downloads;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Optional;

/** Докачивает WorldEdit в plugins/ встроенного Paper: он нужен агенту, чтобы вставить схематику. */
public final class WorldEditInstaller {
    private static final String API = "https://api.modrinth.com/v2/project/worldedit/version";

    private WorldEditInstaller() {
    }

    /** Файл, который надо скачать: адрес, имя и SHA-512. */
    public record Artifact(String url, String fileName, String sha512) {
    }

    /** Скачивает WorldEdit под версию Minecraft. Возвращает файл или пусто, если подходящего нет. */
    public static Optional<Path> install(Path plugins, String minecraftVersion) throws IOException {
        JsonNode versions = Downloads.json(API + "?loaders=" + encode("[\"paper\"]")
            + "&game_versions=" + encode("[\"" + minecraftVersion + "\"]"));
        Optional<Artifact> artifact = pick(versions);
        if (artifact.isEmpty()) {
            return Optional.empty();
        }
        Path target = plugins.resolve(artifact.get().fileName());
        Downloads.file(artifact.get().url(), "SHA-512", artifact.get().sha512(), target);
        return Optional.of(target);
    }

    /** Берёт первый релиз (ответ идёт от новых к старым), иначе первую версию, и её главный файл. */
    public static Optional<Artifact> pick(JsonNode versions) {
        JsonNode chosen = null;
        for (JsonNode version : versions) {
            if ("release".equals(version.path("version_type").asText())) {
                chosen = version;
                break;
            }
            if (chosen == null) {
                chosen = version;
            }
        }
        if (chosen == null) {
            return Optional.empty();
        }
        JsonNode files = chosen.path("files");
        JsonNode file = files.isEmpty() ? null : files.get(0);
        for (JsonNode candidate : files) {
            if (candidate.path("primary").asBoolean()) {
                file = candidate;
                break;
            }
        }
        if (file == null || file.path("url").asText().isEmpty() || file.path("hashes").path("sha512").asText().isEmpty()) {
            return Optional.empty();
        }
        String name = file.path("filename").asText();
        if (name.isEmpty() || name.contains("/") || name.contains("\\") || !name.endsWith(".jar")) {
            return Optional.empty();
        }
        return Optional.of(new Artifact(file.path("url").asText(), name, file.path("hashes").path("sha512").asText()));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
