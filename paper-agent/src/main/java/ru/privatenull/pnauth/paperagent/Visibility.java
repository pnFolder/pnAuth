package ru.privatenull.pnauth.paperagent;

import java.lang.reflect.Method;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Скрыть игрока от игрока: до 1.12 метод без плагина, с 1.13 — с плагином. Выбирается один раз. */
final class Visibility {
    private static final Method WITH_PLUGIN = find("hidePlayer", Plugin.class, Player.class);

    private Visibility() {
    }

    static void hide(Plugin plugin, Player viewer, Player target) {
        if (WITH_PLUGIN != null) {
            try {
                WITH_PLUGIN.invoke(viewer, plugin, target);
                return;
            } catch (ReflectiveOperationException broken) {
                // ниже — старый вариант
            }
        }
        viewer.hidePlayer(target);
    }

    private static Method find(String name, Class<?>... types) {
        try {
            return Player.class.getMethod(name, types);
        } catch (NoSuchMethodException old) {
            return null;
        }
    }
}
