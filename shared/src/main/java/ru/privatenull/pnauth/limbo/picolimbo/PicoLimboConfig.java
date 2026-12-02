package ru.privatenull.pnauth.limbo.picolimbo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class PicoLimboConfig {
    public String bind = null;

    @JsonProperty("welcome_message")
    public String welcomeMessage = null;

    @JsonProperty("action_bar")
    public String actionBar = null;

    @JsonProperty("default_game_mode")
    public String defaultGameMode = null;

    public boolean hardcore = false;

    @JsonProperty("fetch_player_skins")
    public boolean fetchPlayerSkins = false;

    @JsonProperty("reduced_debug_info")
    public boolean reducedDebugInfo = false;

    @JsonProperty("accept_transfers")
    public boolean acceptTransfers = false;

    public Forwarding forwarding = new Forwarding();
    public World world = new World();

    @JsonProperty("server_list")
    public ServerList serverList = new ServerList();

    public Connection connection = new Connection();
    public Compression compression = new Compression();

    @JsonProperty("tab_list")
    public TabList tabList = new TabList();

    public Fly fly = new Fly();

    @JsonProperty("boss_bar")
    public BossBar bossBar = new BossBar();

    public Title title = new Title();
    public Commands commands = new Commands();

    public Endpoint endpoint() {
        return endpoint("127.0.0.1", 25566);
    }

    public Endpoint endpoint(String defaultHost, int defaultPort) {
        String b = bind;
        if (b == null || b.isBlank()) {
            return new Endpoint(defaultHost, defaultPort);
        }
        int separator = b.lastIndexOf(':');
        if (separator <= 0 || separator == b.length() - 1) {
            return new Endpoint(defaultHost, defaultPort);
        }
        try {
            return new Endpoint(b.substring(0, separator), Integer.parseInt(b.substring(separator + 1)));
        } catch (NumberFormatException exception) {
            return new Endpoint(defaultHost, defaultPort);
        }
    }

    public record Endpoint(String host, int port) {
    }

    public static class Forwarding {
        public String method = "NONE";
        public String secret = "";
    }

    public static class World {
        @JsonProperty("spawn_position")
        public List<Double> spawnPosition = List.of(0.0, 320.0, 0.0);

        @JsonProperty("spawn_rotation")
        public List<Double> spawnRotation = List.of(0.0, 0.0);

        public String dimension = "overworld";
        public String time = "day";
        public Experimental experimental = new Experimental();
        public Boundaries boundaries = new Boundaries();

        public static class Experimental {
            @JsonProperty("view_distance")
            public int viewDistance = 2;

            @JsonProperty("schematic_file")
            public String schematicFile = "";

            @JsonProperty("lock_time")
            public boolean lockTime = false;
        }

        public static class Boundaries {
            public boolean enabled = true;

            @JsonProperty("min_y")
            public int minY = -64;

            @JsonProperty("teleport_message")
            public String teleportMessage = "";
        }
    }

    public static class ServerList {
        @JsonProperty("reply_to_status")
        public boolean replyToStatus = false;

        @JsonProperty("max_players")
        public int maxPlayers = 20;

        @JsonProperty("message_of_the_day")
        public String messageOfTheDay = "Authentication lobby";

        @JsonProperty("show_online_player_count")
        public boolean showOnlinePlayerCount = true;

        @JsonProperty("server_icon")
        public String serverIcon = "server-icon.png";
    }

    public static class Connection {
        @JsonProperty("keep_alive_interval_seconds")
        public int keepAliveIntervalSeconds = 15;

        @JsonProperty("allow_unsupported_versions")
        public boolean allowUnsupportedVersions = false;
    }

    public static class Compression {
        public int threshold = -1;
        public int level = 6;
    }

    public static class TabList {
        public boolean enabled = false;
        public String header = "";
        public String footer = "";

        @JsonProperty("player_listed")
        public boolean playerListed = true;
    }

    public static class Fly {
        @JsonProperty("allow_flight")
        public boolean allowFlight = false;

        public boolean flying = false;

        @JsonProperty("flying_speed")
        public double flyingSpeed = 0.05;
    }

    public static class BossBar {
        public boolean enabled = false;
        public String title = "";
        public double health = 1.0;
        public String color = "pink";
        public int division = 0;
    }

    public static class Title {
        public boolean enabled = false;
        public String title = "";
        public String subtitle = "";

        @JsonProperty("fade_in")
        public int fadeIn = 10;

        public int stay = 70;

        @JsonProperty("fade_out")
        public int fadeOut = 20;
    }

    public static class Commands {
        public String spawn = "";
        public String fly = "";

        @JsonProperty("fly_speed")
        public String flySpeed = "";

        public String transfer = "";
    }
}
