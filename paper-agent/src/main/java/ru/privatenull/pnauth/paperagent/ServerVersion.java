package ru.privatenull.pnauth.paperagent;

import org.bukkit.Bukkit;

/** Версия Minecraft работающего сервера: агент один на все, различия решаются по ней. */
final class ServerVersion {
    private ServerVersion() {
    }

    /** Вторая цифра версии: 8 для 1.8.8, 12 для 1.12.2, 21 для 1.21.4; {@code 0}, если не разобрать. */
    static int minor() {
        return minor(Bukkit.getBukkitVersion());
    }

    static int minor(String bukkitVersion) {
        String[] parts = bukkitVersion.split("[.\\-]");
        if (parts.length < 2) {
            return 0;
        }
        try {
            return Integer.parseInt(parts[1]);
        } catch (NumberFormatException broken) {
            return 0;
        }
    }

    /** Схематики Sponge (.schem) и WorldEdit 7 появились вместе с 1.13. */
    static boolean supportsSchematics() {
        return minor() >= 13;
    }
}
