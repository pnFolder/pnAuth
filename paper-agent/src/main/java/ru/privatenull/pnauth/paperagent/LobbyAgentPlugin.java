package ru.privatenull.pnauth.paperagent;

import java.util.Optional;
import java.util.logging.Level;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Поднимается на встроенном Paper-сервере pnAuth (см. {@code PaperLimboProvider} в модуле {@code shared}):
 * пустой мир под лобби, по желанию готовая схематика, и жёсткая изоляция игроков друг от друга и от
 * обычного игрового функционала. Настройки приходят через системные свойства JVM, которые выставляет
 * сам запускающий код — отдельного файла настроек у агента нет, всё решает pnAuth.
 */
public final class LobbyAgentPlugin extends JavaPlugin {
    private final LobbyAgentConfig config = LobbyAgentConfig.fromSystemProperties();
    private LobbyListener listener;

    @Override
    public ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
        // Ни один из generate*-хуков не переопределён: по умолчанию они ничего не кладут в чанк.
        return new ChunkGenerator() {
        };
    }

    @Override
    public void onEnable() {
        try {
            subscribeToOwnerProcessDeath();
            listener = new LobbyListener(this, config);
            getServer().getPluginManager().registerEvents(listener, this);
        } catch (RuntimeException broken) {
            getLogger().log(Level.SEVERE, "Не удалось запустить lobby-агент", broken);
            getServer().shutdown();
        }
    }

    private void subscribeToOwnerProcessDeath() {
        if (config.ownerProcessPid() <= 0) {
            return;
        }
        Optional<ProcessHandle> owner = ProcessHandle.of(config.ownerProcessPid());
        if (owner.isEmpty()) {
            shutdownBecauseOwnerIsGone();
            return;
        }
        owner.get().onExit().whenComplete((handle, error) -> shutdownBecauseOwnerIsGone());
    }

    private void shutdownBecauseOwnerIsGone() {
        getLogger().severe("Процесс, который запустил этот встроенный сервер, не найден — выключаюсь.");
        if (getServer().isPrimaryThread()) {
            getServer().shutdown();
        } else {
            getServer().getScheduler().runTask(this, () -> getServer().shutdown());
        }
    }
}
