package ru.privatenull.pnauth.config;

import java.util.LinkedHashMap;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;
import ru.privatenull.pnauth.config.files.NetworkFile;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.config.yaml.SafeYaml;
import ru.privatenull.pnauth.hub.client.HubApiClient;
import ru.privatenull.pnauth.hub.client.wire.HubConfigBundle;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Режим HUB: настройки и тексты берутся из Hub. Локально остаются только {@code config.yml → network} (как подключиться)
 * и {@code config.yml → database}. Полученные файлы лежат на диске: Hub недоступен — прокси работает на последней копии.
 */
public final class HubConfigSync {
    private static volatile Duration interval = Duration.ofSeconds(30);
    private static volatile String applied = "";
    private static volatile Runnable reload;

    private HubConfigSync() {
    }

    /** Файлы, общие для всех прокси; ничего другого Hub записать на прокси не может. */
    public static List<String> sharedFiles() {
        return ConfigLayout.FILES.stream().filter(file -> !file.paperOnly()).map(ConfigLayout.File::path).toList();
    }

    /** {@code config.yml → network.cluster.hub.check-every}; ноль — не проверять. */
    public static void interval(Duration value) {
        interval = value == null || value.isNegative() ? Duration.ZERO : value;
    }

    public static Duration interval() {
        return interval;
    }

    /** Как перечитать настройки на этой платформе (то же, что /pnauth reload). */
    public static void onChange(Runnable action) {
        reload = action;
    }

    /** Перед чтением настроек: в режиме HUB заменяет файлы теми, что в Hub. */
    public static void pull(Path folder, PnLogger logger) {
        NetworkFile.HubAddress settings = connection(folder);
        if (settings == null) {
            return;
        }
        try (HubApiClient client = new HubApiClient(settings)) {
            HubConfigBundle bundle = client.config().get(10, TimeUnit.SECONDS);
            if (!bundle.error.isEmpty()) {
                warn(logger, bundle.error + ". Остаётся прежняя копия настроек.");
                return;
            }
            int changed = write(folder, bundle.files);
            applied = bundle.version;
            if (logger != null && changed > 0) {
                logger.info("Настройки из Hub: обновлено файлов — " + changed + ".");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (Exception unavailable) {
            warn(logger, "Hub не отдал настройки (" + unavailable.getMessage() + "), используется прежняя копия.");
        }
    }

    /** Спрашивает Hub, не изменились ли настройки, и перечитывает их. */
    public static void check(HubApiClient client) {
        client.config().thenAccept(bundle -> {
            Runnable action = reload;
            if (action == null || !bundle.error.isEmpty() || bundle.version.equals(applied)) {
                return;
            }
            // Запоминаем сразу: настройки с ошибкой не должны перечитываться по кругу.
            applied = bundle.version;
            // Отдельный поток: перезагрузка закрывает то, из чего идёт проверка.
            new Thread(action, "pnauth-hub-reload").start();
        });
    }

    static int write(Path folder, Map<String, String> files) throws IOException {
        int changed = 0;
        for (String path : sharedFiles()) {
            String content = files.get(path);
            if (content == null) {
                continue;
            }
            Path target = folder.resolve(path);
            if (path.equals(ConfigLayout.MAIN)) {
                content = keepLocal(target, content);
            }
            if (Files.isRegularFile(target)) {
                if (Files.readString(target).equals(content)) {
                    continue;
                }
                // Свои файлы прокси сохраняются один раз, до первой замены.
                Path backup = folder.resolve("before-hub").resolve(path);
                if (!Files.exists(backup)) {
                    Files.createDirectories(backup.getParent());
                    Files.copy(target, backup);
                }
            }
            Files.createDirectories(target.toAbsolutePath().getParent());
            Path temporary = target.resolveSibling(target.getFileName() + ".hub");
            Files.writeString(temporary, content);
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            changed++;
        }
        return changed;
    }

    /** Разделы config.yml, которые у каждого прокси свои: Hub их не получает и не заменяет. */
    public static final List<String> LOCAL_SECTIONS = List.of("database", "network");

    private static String keepLocal(Path target, String incoming) throws IOException {
        Map<Object, Object> result = new LinkedHashMap<>();
        if (SafeYaml.create().load(incoming) instanceof Map<?, ?> remote) {
            result.putAll(remote);
        }
        LOCAL_SECTIONS.forEach(result::remove);
        if (Files.isRegularFile(target) && SafeYaml.create().load(Files.readString(target)) instanceof Map<?, ?> own) {
            LOCAL_SECTIONS.forEach(section -> {
                if (own.get(section) != null) {
                    result.put(section, own.get(section));
                }
            });
        }
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setAllowUnicode(true);
        return "# Получено из pnAuth Hub. Локальные здесь только разделы database и network.\n"
            + new Yaml(options).dump(result);
    }

    private static NetworkFile.HubAddress connection(Path folder) {
        try {
            Path network = folder.resolve(ConfigLayout.MAIN);
            if (!Files.isRegularFile(network)
                || !(SafeYaml.create().load(Files.readString(network)) instanceof Map<?, ?> main)
                || !(main.get("network") instanceof Map<?, ?> root)
                || !(root.get("cluster") instanceof Map<?, ?> cluster)
                || !"HUB".equalsIgnoreCase(String.valueOf(cluster.get("mode")).trim())
                || !(cluster.get("hub") instanceof Map<?, ?> hub)) {
                return null;
            }
            NetworkFile.HubAddress settings = new NetworkFile.HubAddress(text(hub.get("url")), text(hub.get("client-id")),
                SecretResolver.resolve(text(hub.get("client-secret"))), 5000);
            // Те же требования, что при обычной загрузке: без них ключ ушёл бы по открытой сети.
            settings.check();
            return settings;
        } catch (IOException | RuntimeException broken) {
            // Ошибку в config.yml → network покажет обычная загрузка.
            return null;
        }
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private static void warn(PnLogger logger, String message) {
        if (logger != null) {
            logger.warning(message);
        }
    }
}
