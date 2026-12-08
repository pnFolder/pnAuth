package ru.privatenull.pnauth.limbo.paper;

import ru.privatenull.pnauth.limbo.process.Downloads;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

/**
 * BungeeGuard на встроенном Paper: прокси передаёт игрока с секретным токеном, а сервер без этого плагина не умеет его
 * проверять и пускает любого. Плагин качается один раз (адрес и контрольная сумма закреплены, как у NanoLimbo) и
 * кладётся в {@code plugins/}, его настройки пишутся из {@code config.yml → limbo.forwarding.tokens}.
 */
public final class BungeeGuardInstaller {
    static final String URL = "https://github.com/lucko/BungeeGuard/releases/download/v1.4.0/BungeeGuard.jar";
    static final String SHA256 = "f2f3a3df266b0d3cc241f67bf87d6cdb6f12ecd0d556bd8e07a5e58dcf7e1d47";
    static final String FILE = "BungeeGuard.jar";

    private BungeeGuardInstaller() {
    }

    /** Ставит или убирает плагин по режиму пересылки; настройки пишутся при каждом запуске. */
    public static void apply(Path plugins, boolean enabled, List<String> tokens) throws IOException {
        Path jar = plugins.resolve(FILE);
        if (!enabled) {
            // Остался от прошлого режима: без токенов он выгонит всех.
            Files.deleteIfExists(jar);
            return;
        }
        Downloads.file(URL, SHA256, jar);
        Path config = plugins.resolve("BungeeGuard").resolve("config.yml");
        Files.createDirectories(config.getParent());
        Files.writeString(config, config(tokens), StandardCharsets.UTF_8);
    }

    /** Файл настроек плагина: токены и тексты отказов. */
    static String config(List<String> tokens) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("allowed-tokens", tokens);
        values.put("no-data-kick-message", "&cНе удалось войти: прокси не передал данные игрока.");
        values.put("invalid-token-kick-message", "&cНе удалось войти.");
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setDefaultScalarStyle(DumperOptions.ScalarStyle.DOUBLE_QUOTED);
        return "# Создаётся pnAuth при каждом запуске встроенного сервера (config.yml → limbo.forwarding): править не нужно.\n"
            + new Yaml(options).dump(values);
    }
}
