package ru.privatenull.pnauth.integration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pnfolder.pnlibrary.api.diagnostics.report.DiagnosticContainer;
import org.pnfolder.pnlibrary.api.logging.LogLevel;
import org.pnfolder.pnlibrary.api.logging.MessageBox;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.api.plugin.ModuleContext;
import org.pnfolder.pnlibrary.api.plugin.PluginBuilder;
import org.pnfolder.pnlibrary.api.plugin.PluginRegistration;
import org.pnfolder.pnlibrary.api.plugin.PluginRegistry;
import org.pnfolder.pnlibrary.api.plugin.lifecycle.PluginLifecycle;
import org.pnfolder.pnlibrary.api.runtime.PnLibrary;
import org.pnfolder.pnlibrary.api.services.ServiceManager;
import org.pnfolder.pnlibrary.api.tasks.TaskHandle;
import org.pnfolder.pnlibrary.api.tasks.TaskScope;
import ru.privatenull.pnauth.api.AuthApi;

import java.lang.reflect.Constructor;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PnLibraryRuntimeTest {
    @Test
    void diagnosticsCoverEverySettingsAndTextFilePaperOnlyOnPaper() {
        List<String> proxy = PnLibraryRuntime.diagnosticFiles("Velocity");
        List<String> paper = PnLibraryRuntime.diagnosticFiles("Paper");
        assertTrue(proxy.contains("config.yml") && proxy.contains("login/password.yml") && proxy.contains("admin.yml"), proxy.toString());
        assertTrue(proxy.contains("login/screen.yml") && proxy.contains("protection/captcha.yml") && proxy.contains("messengers/telegram.yml"), proxy.toString());
        assertFalse(proxy.contains("paper.yml"), proxy.toString());
        assertTrue(paper.contains("paper.yml"), paper.toString());
        assertEquals(proxy.size() + 1, paper.size());
    }

    @Test
    void diagnosticsBelongToTheRegisteredModuleAndRetainPlatformMetadata(@TempDir Path folder) {
        Fixture fixture = new Fixture(false);
        fixture.runtime.register(folder, "Velocity", () -> Map.of("version", "test"));
        try {
            assertEquals("pnauth", fixture.moduleName);
            assertEquals("module", fixture.diagnosticsOwner);
            assertEquals("Velocity", fixture.container.collect().get("platform"));
            assertEquals("test", fixture.container.collect().get("version"));
            assertEquals(false, fixture.container.collect().get("apiAvailable"));
            fixture.runtime.bindApi(stub(AuthApi.class, (method, args) -> null));
            assertEquals(true, fixture.container.collect().get("apiAvailable"));
        } finally {
            fixture.runtime.close();
        }
        assertTrue(fixture.closed);
        assertTrue(fixture.taskCancelled);
    }

    @Test
    void failedStartupIsCriticalAndDoesNotPrintAnEnabledCard(@TempDir Path folder) {
        Fixture fixture = new Fixture(false);
        fixture.runtime.register(folder, "Velocity", Map::of);
        try {
            fixture.runtime.enabled("Velocity");
            assertEquals(List.of(LogLevel.CRITICAL), fixture.levels);
            assertFalse(fixture.enabledCard);
        } finally {
            fixture.runtime.close();
        }
    }

    @Test
    void registrationStillClosesWhenTheShutdownCardFails(@TempDir Path folder) {
        Fixture fixture = new Fixture(true);
        fixture.runtime.register(folder, "Velocity", Map::of);
        assertThrows(IllegalStateException.class, fixture.runtime::close);
        assertTrue(fixture.closed);
        assertTrue(fixture.taskCancelled);
    }

    @SuppressWarnings("unchecked")
    private static final class Fixture {
        private final boolean failCard;
        boolean closed = false;
        boolean enabledCard = false;
        boolean taskCancelled = false;
        String moduleName;
        String diagnosticsOwner;
        DiagnosticContainer container;
        final List<LogLevel> levels = new ArrayList<>();
        private final PnLogger logger = (level, message, error, context) -> levels.add(level);
        private PluginBuilder builder;
        private MessageBox box;
        private String phase = "plugin";
        private final PluginLifecycle lifecycle = stub(PluginLifecycle.class, (method, args) -> {
            if ("enabled".equals(method)) {
                enabledCard = true;
            }
            return box;
        });
        private final TaskScope scope = stub(TaskScope.class, (method, args) ->
            stub(TaskHandle.class, (handleMethod, handleArgs) -> {
                if ("cancel".equals(handleMethod)) {
                    taskCancelled = true;
                }
                return null;
            })
        );
        private final ModuleContext module = stub(ModuleContext.class, (method, args) -> switch (method) {
            case "getLogger" -> logger;
            case "getTasks" -> scope;
            case "getLifecycle" -> lifecycle;
            case "getServices" -> stub(ServiceManager.class, (m, a) -> null);
            case "isClosed" -> closed;
            default -> null;
        });
        private final PluginRegistration registration = stub(PluginRegistration.class, (method, args) -> switch (method) {
            case "registerModule" -> {
                moduleName = args[0].toString();
                phase = "module";
                ((Consumer<PluginBuilder>) args[1]).accept(builder);
                yield module;
            }
            case "close" -> {
                closed = true;
                yield null;
            }
            case "isClosed" -> closed;
            default -> null;
        });
        private final PluginRegistry registry = stub(PluginRegistry.class, (method, args) -> {
            ((Consumer<PluginBuilder>) args[1]).accept(builder);
            return registration;
        });
        final PnLibraryRuntime runtime;

        private Fixture(boolean failCard) {
            this.failCard = failCard;
            this.box = stub(MessageBox.class, (method, args) -> {
                if ("show".equals(method) && this.failCard) {
                    throw new IllegalStateException("card failed");
                }
                return "show".equals(method) ? null : box;
            });
            this.builder = stub(PluginBuilder.class, (method, args) -> {
                if ("diagnostics".equals(method)) {
                    diagnosticsOwner = phase;
                    container = (DiagnosticContainer) args[1];
                }
                return builder;
            });
            PnLibrary library = stub(PnLibrary.class, (method, args) -> "getPlugins".equals(method) ? registry : null);
            try {
                Constructor<PnLibraryRuntime> constructor = PnLibraryRuntime.class.getDeclaredConstructor(Object.class, PnLibrary.class);
                constructor.setAccessible(true);
                this.runtime = constructor.newInstance(this, library);
            } catch (Exception exception) {
                throw new RuntimeException(exception);
            }
        }
    }

    @FunctionalInterface
    private interface StubCall {
        Object invoke(String method, Object[] args);
    }

    @SuppressWarnings("unchecked")
    private static <T> T stub(Class<T> type, StubCall call) {
        return (T) Proxy.newProxyInstance(
            type.getClassLoader(),
            new Class<?>[] {type},
            (proxy, method, args) -> call.invoke(method.getName(), args != null ? args : new Object[0])
        );
    }
}
