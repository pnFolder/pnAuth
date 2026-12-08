package ru.privatenull.pnauth.limbo.paper;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldEditInstallerTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    void takesNewestReleasePrimaryFile() throws Exception {
        var versions = JSON.readTree("""
            [{"version_type":"beta","files":[{"url":"https://cdn/beta.jar","filename":"beta.jar","primary":true,"hashes":{"sha512":"b"}}]},
             {"version_type":"release","files":[
               {"url":"https://cdn/sources.jar","filename":"we-sources.jar","primary":false,"hashes":{"sha512":"s"}},
               {"url":"https://cdn/we.jar","filename":"worldedit-bukkit-7.3.jar","primary":true,"hashes":{"sha512":"abc"}}]}]
            """);
        var artifact = WorldEditInstaller.pick(versions).orElseThrow();
        assertEquals("worldedit-bukkit-7.3.jar", artifact.fileName());
        assertEquals("abc", artifact.sha512());
    }

    @Test
    void emptyAnswerMeansNothingToInstall() throws Exception {
        assertTrue(WorldEditInstaller.pick(JSON.readTree("[]")).isEmpty());
    }

    @Test
    void rejectsPathInFileNameAndMissingHash() throws Exception {
        assertTrue(WorldEditInstaller.pick(JSON.readTree("""
            [{"version_type":"release","files":[{"url":"https://x/a.jar","filename":"../evil.jar","hashes":{"sha512":"a"}}]}]
            """)).isEmpty());
        assertTrue(WorldEditInstaller.pick(JSON.readTree("""
            [{"version_type":"release","files":[{"url":"https://x/a.jar","filename":"a.jar","hashes":{}}]}]
            """)).isEmpty());
    }
}
