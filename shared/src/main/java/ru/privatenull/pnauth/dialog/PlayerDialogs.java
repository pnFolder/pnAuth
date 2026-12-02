package ru.privatenull.pnauth.dialog;

import org.pnfolder.pnlibrary.api.audience.OnlinePlayer;
import ru.privatenull.pnauth.dialog.model.DialogForm;

import java.util.Optional;
import java.util.UUID;

/** Creates and manages dialogs independently from an authentication flow. */
public interface PlayerDialogs {
    boolean supported(OnlinePlayer player);

    DialogHandle show(OnlinePlayer player, PlayerDialog dialog);

    /** Opens a high-level form whose button action identifiers are generated and routed internally. */
    default DialogHandle show(OnlinePlayer player, DialogForm form) {
        return form.show(this, player);
    }

    Optional<DialogHandle> find(UUID playerId, String dialogId);

    boolean close(UUID playerId, String dialogId);

    void closeAll(UUID playerId);
}
