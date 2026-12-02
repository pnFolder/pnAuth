package ru.privatenull.pnauth.routing;

import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import java.util.List;
import java.util.Optional;

/** Strategy for selecting the target server among multiple candidates. */
public interface ServerBalancer {
    Optional<String> selectServer(List<String> targets, NetworkProxy proxy);
}
