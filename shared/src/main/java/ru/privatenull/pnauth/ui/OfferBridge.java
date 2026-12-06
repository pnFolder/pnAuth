package ru.privatenull.pnauth.ui;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.pnfolder.pnlibrary.api.audience.OnlinePlayer;
import ru.privatenull.pnauth.command.AuthCommandService;

/** Связывает шаг «Защитить аккаунт?» с экраном: отправка карточки игроку и кнопка «пропустить». */
final class OfferBridge {
    private OfferBridge() {
    }

    static void wire(AuthCommandService commands, Function<UUID, OnlinePlayer> players, AuthUiRenderer renderer) {
        commands.offer().sender((id, text) -> {
            OnlinePlayer online = players.apply(id);
            if (online != null) {
                online.sendMessage(renderer.renderText(text));
            }
        });
    }

    /** {@code /pnauthmenu offer skip}: пропускает шаг; {@code false}, если это другая команда. */
    static boolean skip(AuthCommandService commands, UUID playerId, List<String> args) {
        boolean skip = args.size() == 2 && "offer".equalsIgnoreCase(args.get(0)) && "skip".equalsIgnoreCase(args.get(1));
        if (skip) {
            commands.offer().skip(playerId);
        }
        return skip;
    }
}
