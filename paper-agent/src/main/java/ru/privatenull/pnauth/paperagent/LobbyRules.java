package ru.privatenull.pnauth.paperagent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Что разрешено игрокам в лобби. Пустые правила — полная изоляция: ничего нельзя, никого не видно. */
final class LobbyRules {
    private final int flags;
    private final String gameMode;
    private final List<String> commands;

    private static final int CHAT = 1;
    private static final int BUILD = 1 << 1;
    private static final int INTERACT = 1 << 2;
    private static final int DROP = 1 << 3;
    private static final int DAMAGE = 1 << 4;
    private static final int MOBS = 1 << 5;
    private static final int HUNGER = 1 << 6;
    private static final int SEE_EACH_OTHER = 1 << 7;
    private static final int JOIN_MESSAGES = 1 << 8;

    private LobbyRules(int flags, String gameMode, List<String> commands) {
        this.flags = flags;
        this.gameMode = gameMode;
        this.commands = commands;
    }

    /** Полная изоляция. */
    static LobbyRules strict() {
        return new LobbyRules(0, "", Collections.<String>emptyList());
    }

    static Builder builder() {
        return new Builder();
    }

    boolean chat() {
        return has(CHAT);
    }

    boolean build() {
        return has(BUILD);
    }

    boolean interact() {
        return has(INTERACT);
    }

    boolean drop() {
        return has(DROP);
    }

    boolean damage() {
        return has(DAMAGE);
    }

    boolean mobs() {
        return has(MOBS);
    }

    boolean hunger() {
        return has(HUNGER);
    }

    boolean seeEachOther() {
        return has(SEE_EACH_OTHER);
    }

    boolean joinMessages() {
        return has(JOIN_MESSAGES);
    }

    /** Режим игры при входе большими буквами ({@code CREATIVE}); пусто — не менять. */
    String gameMode() {
        return gameMode;
    }

    /** Разрешённые команды без {@code /}, в нижнем регистре. */
    List<String> commands() {
        return commands;
    }

    /** Можно ли ввести эту строку чата как команду. */
    boolean commandAllowed(String line) {
        String name = line.startsWith("/") ? line.substring(1) : line;
        int space = name.indexOf(' ');
        return commands.contains((space < 0 ? name : name.substring(0, space)).toLowerCase(Locale.ROOT));
    }

    private static LobbyRules of(int flags, String gameMode, List<String> commands) {
        return new LobbyRules(flags, gameMode, Collections.unmodifiableList(new ArrayList<String>(commands)));
    }

    private boolean has(int flag) {
        return (flags & flag) != 0;
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof LobbyRules)) {
            return false;
        }
        LobbyRules rules = (LobbyRules) other;
        return flags == rules.flags && gameMode.equals(rules.gameMode) && commands.equals(rules.commands);
    }

    @Override
    public int hashCode() {
        return 31 * (31 * flags + gameMode.hashCode()) + commands.hashCode();
    }

    @Override
    public String toString() {
        return "LobbyRules{flags=" + Integer.toBinaryString(flags) + ", gameMode=" + gameMode + ", commands=" + commands + "}";
    }

    static final class Builder {
        private int flags;
        private String gameMode = "";
        private final List<String> commands = new ArrayList<String>();

        Builder chat(boolean on) {
            return flag(CHAT, on);
        }

        Builder build(boolean on) {
            return flag(BUILD, on);
        }

        Builder interact(boolean on) {
            return flag(INTERACT, on);
        }

        Builder drop(boolean on) {
            return flag(DROP, on);
        }

        Builder damage(boolean on) {
            return flag(DAMAGE, on);
        }

        Builder mobs(boolean on) {
            return flag(MOBS, on);
        }

        Builder hunger(boolean on) {
            return flag(HUNGER, on);
        }

        Builder seeEachOther(boolean on) {
            return flag(SEE_EACH_OTHER, on);
        }

        Builder joinMessages(boolean on) {
            return flag(JOIN_MESSAGES, on);
        }

        Builder gameMode(String mode) {
            this.gameMode = mode == null ? "" : mode.trim().toUpperCase(Locale.ROOT);
            return this;
        }

        Builder commands(Iterable<String> all) {
            for (String command : all) {
                command(command);
            }
            return this;
        }

        Builder command(String command) {
            if (command != null && !command.trim().isEmpty()) {
                commands.add(command.trim().replaceFirst("^/", "").toLowerCase(Locale.ROOT));
            }
            return this;
        }

        LobbyRules build() {
            return of(flags, gameMode, commands);
        }

        private Builder flag(int flag, boolean on) {
            flags = on ? flags | flag : flags & ~flag;
            return this;
        }
    }
}
