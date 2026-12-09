package ru.privatenull.pnauth.paperagent;

import java.io.File;
import java.util.logging.Level;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Поднимается на встроенном Paper-сервере pnAuth (см. {@code PaperLimboProvider} в модуле {@code shared}):
 * лобби вместо игрового мира, по желанию готовая схематика и книга-инструкция, и жёсткая изоляция игроков друг
 * от друга и от обычного игрового функционала. Один и тот же jar работает на Paper 1.8.8, 1.12.2, 1.16.5 и
 * новее. Настройки лежат в {@code plugins/pnAuthLobbyAgent/config.yml}: их пишет сам запускающий код при каждом
 * запуске (по {@code config.yml → limbo}), руками править не нужно.
 */
public final class LobbyAgentPlugin extends JavaPlugin {
    private LobbyAgentConfig config;

    @Override
    public ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
        // Ни один из generate*-хуков не переопределён: по умолчанию они ничего не кладут в чанк.
        return new ChunkGenerator() {
        };
    }

    @Override
    public void onEnable() {
        try {
            config = LobbyAgentConfig.load(new File(getDataFolder(), LobbyAgentConfig.FILE));
            if (config.ownerProcessPid() > 0) {
                OwnerWatch.start(config.ownerProcessPid(), 5, this::shutdownBecauseOwnerIsGone);
            }
            LobbyListener lobby = new LobbyListener(this, config);
            getServer().getPluginManager().registerEvents(lobby, this);
            watchRules(new File(getDataFolder(), LobbyAgentConfig.FILE), lobby);
            getLogger().info("pnAuth lobby-агент на Minecraft 1." + ServerVersion.minor());
        } catch (RuntimeException broken) {
            getLogger().log(Level.SEVERE, "Не удалось запустить lobby-агент", broken);
            getServer().shutdown();
        }
    }

    /** Раз в две секунды смотрит на файл: pnAuth переписал его при /auth reload — правила применяются без перезапуска. */
    private void watchRules(final File file, final LobbyListener lobby) {
        final long[] seen = {file.lastModified(), file.length()};
        getServer().getScheduler().runTaskTimer(this, new Runnable() {
            @Override
            public void run() {
                long modified = file.lastModified();
                long size = file.length();
                if (modified == seen[0] && size == seen[1]) {
                    return;
                }
                seen[0] = modified;
                seen[1] = size;
                try {
                    config.rules(LobbyAgentConfig.rulesOf(YamlConfiguration.loadConfiguration(file)));
                    lobby.rulesChanged();
                    getLogger().info("Правила лобби обновлены из config.yml");
                } catch (RuntimeException broken) {
                    getLogger().log(Level.WARNING, "Не удалось перечитать правила, остаются прежние", broken);
                }
            }
        }, 40L, 40L);
    }

    private void shutdownBecauseOwnerIsGone() {
        getLogger().severe("Процесс, который запустил этот встроенный сервер, не найден — выключаюсь.");
        // Поток слежения не главный: выключать сервер надо из главного.
        getServer().getScheduler().runTask(this, new Runnable() {
            @Override
            public void run() {
                getServer().shutdown();
            }
        });
    }
}
