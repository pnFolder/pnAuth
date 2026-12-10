package ru.privatenull.pnauth.bungee.listener;

import net.md_5.bungee.api.connection.ProxiedPlayer;

/**
 * Принимает ли клиент пакеты игры. На 1.20.2+ при заходе он сначала в настройке (CONFIGURATION), и полоса или
 * заголовок в этот момент выкидывают его с прокси. В API BungeeCord этого нет, поэтому спрашиваем соединение.
 */
final class GameState {
    private GameState() {
    }

    static boolean ready(ProxiedPlayer player) {
        try {
            Object channel = player.getClass().getMethod("getCh").invoke(player);
            Object protocol = channel.getClass().getMethod("getEncodeProtocol").invoke(channel);
            return "GAME".equals(((Enum<?>) protocol).name());
        } catch (ReflectiveOperationException | RuntimeException unknown) {
            return true;
        }
    }
}
