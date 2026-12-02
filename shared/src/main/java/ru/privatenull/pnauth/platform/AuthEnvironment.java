package ru.privatenull.pnauth.platform;

import org.pnfolder.pnlibrary.api.audience.Audiences;
import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.plugin.ModuleContext;
import org.pnfolder.pnlibrary.api.tasks.TaskScope;
import ru.privatenull.pnauth.dialog.PlayerDialogs;
import ru.privatenull.pnauth.display.PlayerDisplay;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/** Dependencies for auth dialogs; players, network and scheduling come directly from pnLibrary. */
public class AuthEnvironment {
    public final Audiences audiences;
    public final ModuleContext module;
    public final PlayerDialogs dialogs;
    public final PlayerDisplay display;
    public final NetworkProxy proxy;
    public final String serverName;
    public final Function<UUID, Object> taskTarget;

    public AuthEnvironment(
        Audiences audiences,
        ModuleContext module,
        PlayerDialogs dialogs,
        PlayerDisplay display,
        NetworkProxy proxy,
        String serverName
    ) {
        this(audiences, module, dialogs, display, proxy, serverName, id -> null);
    }

    public AuthEnvironment(
        Audiences audiences,
        ModuleContext module,
        PlayerDialogs dialogs,
        PlayerDisplay display,
        NetworkProxy proxy,
        String serverName,
        Function<UUID, Object> taskTarget
    ) {
        this.audiences = Objects.requireNonNull(audiences, "audiences");
        this.module = Objects.requireNonNull(module, "module");
        this.dialogs = Objects.requireNonNull(dialogs, "dialogs");
        this.display = Objects.requireNonNull(display, "display");
        this.proxy = proxy;
        this.serverName = Objects.requireNonNull(serverName, "serverName");
        this.taskTarget = taskTarget != null ? taskTarget : id -> null;
    }

    public Audiences audiences() {
        return audiences;
    }

    public Audiences getAudiences() {
        return audiences;
    }

    public ModuleContext module() {
        return module;
    }

    public ModuleContext getModule() {
        return module;
    }

    public PlayerDialogs dialogs() {
        return dialogs;
    }

    public PlayerDialogs getDialogs() {
        return dialogs;
    }

    public PlayerDisplay display() {
        return display;
    }

    public PlayerDisplay getDisplay() {
        return display;
    }

    public NetworkProxy proxy() {
        return proxy;
    }

    public NetworkProxy getProxy() {
        return proxy;
    }

    public String serverName() {
        return serverName;
    }

    public String getServerName() {
        return serverName;
    }

    public Object taskTarget(UUID playerId) {
        return taskTarget.apply(playerId);
    }

    public TaskScope tasks() {
        return module.getTasks();
    }

    public TaskScope getTasks() {
        return module.getTasks();
    }

    public EventScope events() {
        return module.getEvents();
    }

    public EventScope getEvents() {
        return module.getEvents();
    }
}
