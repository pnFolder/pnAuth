package ru.privatenull.pnauth.api;

import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.services.ServiceManager;
import ru.privatenull.pnauth.display.PlayerDisplay;
import ru.privatenull.pnauth.extension.AuthExtensionRegistry;
import ru.privatenull.pnauth.platform.AuthEnvironment;

/** Generic extension surface. Consumers do not need to depend on authentication services. */
public interface ExtensionKernel {
    EventScope events();

    AuthExtensionRegistry extensions();

    PlayerDisplay display();

    AuthEnvironment platform();

    ServiceManager services();
}
