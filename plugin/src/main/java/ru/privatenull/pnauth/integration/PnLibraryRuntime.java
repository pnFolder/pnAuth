package ru.privatenull.pnauth.integration;

import org.pnfolder.pnlibrary.api.diagnostics.DiagnosticConfiguration;
import org.pnfolder.pnlibrary.api.diagnostics.report.DiagnosticContainer;
import org.pnfolder.pnlibrary.api.platform.PlatformType;
import org.pnfolder.pnlibrary.api.plugin.ModuleContext;
import org.pnfolder.pnlibrary.api.plugin.PluginRegistration;
import ru.privatenull.pnauth.libs.Libraries;
import org.pnfolder.pnlibrary.api.remote.RemotePolicySettings;
import org.pnfolder.pnlibrary.api.remote.result.PolicyErrorAction;
import org.pnfolder.pnlibrary.api.runtime.PnLibrary;
import org.pnfolder.pnlibrary.api.runtime.PnLibraryProvider;
import org.pnfolder.pnlibrary.api.tasks.TaskHandle;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskExecution;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.config.ConfigLayout;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.velocity.PnAuthBuild;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * pnLibrary integration shared by BungeeCord, Velocity and Paper. Loaded only after the pnLibrary bootstrap
 * confirmed that a suitable runtime is installed. Commands, events and tasks belong to this module.
 */
public class PnLibraryRuntime implements AutoCloseable {
    public static final String MINIMUM_VERSION = PnAuthBuild.PN_LIBRARY_VERSION;
    private static final String MODULE_ID = "pnauth";

    // Ключ - название платформы, которое передаёт плагин; у каждой платформы свой проект в bStats.
    private static final Map<PlatformType, Integer> BSTATS_PROJECT_IDS = Map.of(
        PlatformType.BUKKIT, 35046,
        PlatformType.BUNGEECORD, 35051,
        PlatformType.VELOCITY, 35052
    );
    private static final String POLICY_SOURCE =
        "https://raw.githubusercontent.com/pnFolder/pnlibrary-policy/main/.pnlibrary/policies/PnAuthPolicy.java";
    private static final String ARTIFACT_PATTERN = "(?i)^pnAuth-[0-9].*[.]jar$";
    private static final String SECRET_KEYS =
        "(?i).*(password|passwd|secret|token|key|salt|uri|url|user(name)?|webhook|api|address|proxy)$";

    private final Object owner;
    private final PnLibrary runtime;
    private PluginRegistration registration;
    private ModuleContext module;
    private volatile AuthApi auth;
    private TaskHandle maintenance;

    private PnLibraryRuntime(Object owner, PnLibrary runtime) {
        this.owner = owner;
        this.runtime = runtime;
    }

    public static PnLibraryRuntime connect(Object owner) {
        PnLibrary runtime = PnLibraryProvider.get();
        if (!runtime.isAtLeastVersion(MINIMUM_VERSION)) {
            throw new IllegalStateException(
                "pnAuth требует pnLibrary " + MINIMUM_VERSION + " или новее, установлена " + runtime.getVersion()
            );
        }
        return new PnLibraryRuntime(owner, runtime);
    }

    /**
     * Файлы для отчёта диагностики: все настройки из {@link ConfigLayout#FILES} ({@code paper.yml} только на Paper).
     * Секреты и адреса скрываются по {@link #SECRET_KEYS}.
     */
    static List<String> diagnosticFiles(String platform) {
        boolean paper = "Paper".equalsIgnoreCase(platform);
        List<String> files = new ArrayList<>();
        for (ConfigLayout.File file : ConfigLayout.FILES) {
            if (!file.paperOnly() || paper) {
                files.add(file.path());
            }
        }
        return List.copyOf(files);
    }

    /** Registers pnAuth with the policy, diagnostics and update services. */
    public void register(Path dataFolder, String platform, Supplier<Map<String, Object>> snapshot) {
        if (registration != null) {
            throw new IllegalStateException("pnAuth уже зарегистрирован в pnLibrary");
        }
        PluginRegistration created = runtime.getPlugins().register(owner, builder -> {
            // bStats держит отдельный проект на каждую платформу; без ID платформы метрики не включаются.
            builder.metrics(m -> m.bStats(BSTATS_PROJECT_IDS));
            builder
                // A policy that cannot be checked (offline, JRE without a compiler) never stops pnAuth;
                // only an explicit denial from the policy does.
                .remotePolicy(
                    RemotePolicySettings.builder()
                        .source(POLICY_SOURCE)
                        .onError(PolicyErrorAction.KEEP_RUNNING)
                        .build()
                )
                .updates("pnFolder", "pnAuth", updater -> updater.artifact(ARTIFACT_PATTERN, 17));
        });
        this.registration = created;
        try {
            DiagnosticContainer.Builder container = DiagnosticContainer.builder(MODULE_ID);
            for (String file : diagnosticFiles(platform)) {
                container.configuration(DiagnosticConfiguration.builder(file).secretKeyRegex(SECRET_KEYS).build());
            }
            this.module = created.registerModule(MODULE_ID, setup ->
                setup.diagnostics(
                    dataFolder,
                    container
                        .snapshot(() -> {
                            Map<String, Object> result = new LinkedHashMap<>();
                            result.put("platform", platform);
                            result.put("apiAvailable", auth != null);
                            Map<String, Object> extra = snapshot.get();
                            if (extra != null) {
                                result.putAll(extra);
                            }
                            if (auth instanceof AuthService service) {
                                result.put("auth", service.diagnosticSnapshot());
                            }
                            return result;
                        })
                        .build()
                )
            );
            // Драйверы баз, JNA и BouncyCastle в jar не лежат: pnLibrary скачивает их, когда они впервые нужны.
            var libraries = Objects.requireNonNull(module).getLibraries();
            // Без загрузчика библиотек (проверки без настоящей pnLibrary) всё уже лежит в classpath.
            Libraries.use(libraries == null ? null : libraries::load);
            // Jackson нужен почти сразу (сообщения, конфиги), поэтому качается на старте, до первого использования.
            Libraries.ensure(Libraries.Lib.JACKSON);
            MessageComponents.logging(context().getLogger().with("component", "messages"));
            this.maintenance = Objects.requireNonNull(module).getTasks().schedule(
                TaskSpec.builder()
                    .key("pnauth:maintenance")
                    .execution(TaskExecution.async())
                    .delay(Duration.ofMinutes(1))
                    .interval(Duration.ofMinutes(1))
                    .action(ctx -> {
                        if (auth instanceof AuthService service) {
                            service.maintenance();
                        }
                    })
                    .build()
            );
        } catch (RuntimeException failure) {
            MessageComponents.logging(null);
            this.module = null;
            closeRegistration();
            throw failure;
        }
    }

    public ModuleContext context() {
        if (module == null) {
            throw new IllegalArgumentException("pnAuth module is not registered");
        }
        return module;
    }

    public synchronized void bindApi(AuthApi api) {
        ModuleContext context = module;
        if (context == null) {
            return;
        }
        auth = api;
        if (context.isClosed()) {
            return;
        }
        context.getServices().unregister(AuthApi.class);
        if (api != null) {
            context.getServices().register(AuthApi.class, api);
        }
    }

    /** Prints the "enabled" card in the console. */
    public void enabled(String platform) {
        if (auth == null) {
            context().getLogger().critical("pnAuth initialization did not produce an active authentication service");
            return;
        }
        ModuleContext currentModule = module;
        if (currentModule != null) {
            currentModule.getLifecycle().enabled()
                .ok("Платформа", platform)
                .show();
        }
    }

    @Override
    public synchronized void close() {
        bindApi(null);
        auth = null;
        if (maintenance != null) {
            maintenance.cancel();
            maintenance = null;
        }
        ModuleContext closing = module;
        module = null;
        try {
            if (closing != null && !closing.isClosed()) {
                closing.getLifecycle().disabled().show();
            }
        } finally {
            MessageComponents.logging(null);
            closeRegistration();
        }
    }

    private void closeRegistration() {
        Libraries.use(null);
        PluginRegistration closing = registration;
        registration = null;
        if (closing != null && !closing.isClosed()) {
            closing.close();
        }
    }
}
