package ru.privatenull.pnauth.config;

import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.config.settings.ClusterSettings;
import ru.privatenull.pnauth.config.yaml.SafeYaml;
import ru.privatenull.pnauth.hub.client.HubApiClient;
import ru.privatenull.pnauth.hub.client.wire.HubConfigBundle;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import ru.privatenull.pnauth.cluster.ClusterMode;

/**
 * Режим HUB: настройки и тексты берутся из Hub. Локально остаются только {@code network.yml} (как подключиться)
 * и {@code database.yml}. Полученные файлы лежат на диске: Hub недоступен — прокси работает на последней копии.
 */
public final class HubConfigSync {
    private static volatile Duration interval = Duration.ofSeconds(30);
    private static volatile String applied = "";
    private static volatile Runnable reload;

    private HubConfigSync() {
    }

    /** Файлы, общие для всех прокси; ничего другого Hub записать на прокси не может. */
    public static List<String> sharedFiles() {
        List<String> files = new ArrayList<>(List.of(ConfigLayout.MAIN, ConfigLayout.SERVERS, ConfigLayout.COMMANDS,
            ConfigLayout.SECURITY, ConfigLayout.METHODS, ConfigLayout.MESSENGERS, ConfigLayout.LIMBO));
        MessageLayout.FILES.forEach(text -> files.add(text.path()));
        return files;
    }

    /** {@code network.yml → cluster.hub.check-every}; ноль — не проверять. */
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
        ClusterSettings.Hub settings = connection(folder);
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

    private static ClusterSettings.Hub connection(Path folder) {
        try {
            Path network = folder.resolve(ConfigLayout.NETWORK);
            if (!Files.isRegularFile(network)
                || !(SafeYaml.create().load(Files.readString(network)) instanceof Map<?, ?> root)
                || !(root.get("cluster") instanceof Map<?, ?> cluster)
                || !"HUB".equalsIgnoreCase(String.valueOf(cluster.get("mode")).trim())
                || !(cluster.get("hub") instanceof Map<?, ?> hub)) {
                return null;
            }
            ClusterSettings.Hub settings = new ClusterSettings.Hub(text(hub.get("url")), text(hub.get("client-id")),
                SecretResolver.resolve(text(hub.get("client-secret"))), 5000);
            // Те же требования, что при обычной загрузке: без них ключ ушёл бы по открытой сети.
            new ClusterSettings(ClusterMode.HUB, "node", null, settings);
            return settings;
        } catch (IOException | RuntimeException broken) {
            // Ошибку в network.yml покажет обычная загрузка.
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
