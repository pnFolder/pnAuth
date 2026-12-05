package ru.privatenull.pnauth.hub.config;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;
import ru.privatenull.pnauth.config.HubConfigSync;
import ru.privatenull.pnauth.config.yaml.SafeYaml;
import ru.privatenull.pnauth.hub.client.wire.HubConfigBundle;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Файлы, которые получает прокси: общие из {@code pnauth/}, а поверх них — только отличия из
 * {@code pnauth/proxies/<client-id>/}. Токены ботов прокси не отдаются: боты работают в Hub.
 * Файлы читаются с диска при каждом запросе, поэтому правки расходятся без перезапуска Hub.
 */
public final class HubProxyFiles {
    private final Path folder;

    public HubProxyFiles(Path folder) {
        this.folder = folder;
    }

    public HubConfigBundle bundle(String clientId) {
        HubConfigBundle bundle = new HubConfigBundle();
        // Имя клиента становится папкой: ничего, что вывело бы за её пределы.
        boolean safe = clientId != null && clientId.matches("[A-Za-z0-9_-][A-Za-z0-9._-]{0,63}");
        Path own = safe ? folder.resolve("proxies").resolve(clientId) : null;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (String path : HubConfigSync.sharedFiles()) {
                String content;
                try {
                    content = read(path, own);
                } catch (Broken broken) {
                    bundle.error = "Ошибка в файле Hub: " + broken.getMessage();
                    break;
                }
                if (content == null) {
                    continue;
                }
                bundle.files.put(path, content);
                digest.update((path + "\n" + content).getBytes(StandardCharsets.UTF_8));
            }
            bundle.version = HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
        if (!bundle.error.isEmpty()) {
            bundle.files.clear();
            bundle.version = "";
        }
        return bundle;
    }

    private String read(String path, Path own) {
        Path common = folder.resolve(path);
        Path special = own == null ? null : own.resolve(path);
        boolean differs = special != null && Files.isRegularFile(special);
        if (!Files.isRegularFile(common) && !differs) {
            return null;
        }
        String current = path;
        try {
            String text = Files.isRegularFile(common) ? Files.readString(common) : "";
            Object value = SafeYaml.create().load(text);
            boolean rewrite = false;
            if (differs) {
                current = "proxies/" + own.getFileName() + "/" + path;
                value = merge(value, SafeYaml.create().load(Files.readString(special)));
                rewrite = true;
            }
            if (path.equals("config.yml") && value instanceof Map<?, ?> main) {
                Map<Object, Object> shared = new LinkedHashMap<>(main);
                HubConfigSync.LOCAL_SECTIONS.forEach(shared::remove);
                value = shared;
                rewrite = true;
            }
            if (path.startsWith("messengers/") && value instanceof Map<?, ?> file && file.get("bot") != null) {
                Map<Object, Object> bot = new LinkedHashMap<>(file);
                bot.put("bot", withoutSecrets(file.get("bot")));
                value = bot;
                rewrite = true;
            }
            if (!rewrite) {
                return text;
            }
            DumperOptions options = new DumperOptions();
            options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
            options.setAllowUnicode(true);
            return "# Получено из pnAuth Hub. Правьте файлы в Hub: здесь они перезаписываются.\n"
                + (value == null ? "" : new Yaml(options).dump(value));
        } catch (IOException | RuntimeException broken) {
            // Текст ошибки может содержать строку с токеном, поэтому только имя файла.
            throw new Broken(current);
        }
    }

    private static final class Broken extends RuntimeException {
        private Broken(String file) {
            super(file);
        }
    }

    private static Object merge(Object common, Object special) {
        if (common instanceof Map<?, ?> base && special instanceof Map<?, ?> over) {
            Map<Object, Object> result = new LinkedHashMap<>(base);
            over.forEach((key, value) -> result.put(key, merge(result.get(key), value)));
            return result;
        }
        return special == null ? common : special;
    }

    private static Object withoutSecrets(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<Object, Object> result = new LinkedHashMap<>();
            map.forEach((key, entry) -> {
                String name = String.valueOf(key).toLowerCase(Locale.ROOT);
                boolean secret = entry instanceof String
                    && (name.contains("token") || name.contains("secret") || name.contains("password"));
                result.put(key, secret ? "" : withoutSecrets(entry));
            });
            return result;
        }
        return value;
    }
}
