package ru.privatenull.pnauth.config;

import org.pnfolder.pnlibrary.api.config.ConfigDocument;
import org.pnfolder.pnlibrary.api.config.ConfigSteps;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

class AuthConfigSteps extends ConfigSteps<PnAuthYamlConfig> {
    AuthConfigSteps() {
        version(2, changes -> {
        });
    }

    @Override
    public List<Integer> applyTo(ConfigDocument document, int fromVersion) {
        // A no-op migration would re-render YAML and discard administrator comments.
        if (fromVersion >= getLatestVersion() || !migrateRoutes(document)) {
            return new ArrayList<>();
        }
        return super.applyTo(document, fromVersion);
    }

    private boolean migrateRoutes(ConfigDocument document) {
        Object rawServersObject = document.get("servers");
        if (!(rawServersObject instanceof Map<?, ?> rawServers)) {
            return false;
        }
        if (rawServers.containsKey("auth") || rawServers.containsKey("backend")) {
            return false;
        }
        Set<String> legacyKeys = Set.of(
            "auth-server",
            "auth-servers",
            "backend-server",
            "backend-servers",
            "max-players-per-server",
            "server-limits"
        );
        boolean hasLegacyKey = false;
        for (Object key : rawServers.keySet()) {
            if (key != null && legacyKeys.contains(key.toString())) {
                hasLegacyKey = true;
                break;
            }
        }
        if (!hasLegacyKey) {
            return false;
        }
        Object rawDefaultOnline = rawServers.get("max-players-per-server");
        int defaultOnline = rawDefaultOnline instanceof Number number ? Math.max(1, number.intValue()) : 100;
        Map<String, Integer> limits = new LinkedHashMap<>();
        Object rawLimitsObject = rawServers.get("server-limits");
        if (rawLimitsObject instanceof Map<?, ?> rawLimits) {
            for (Map.Entry<?, ?> entry : rawLimits.entrySet()) {
                String name = entry.getKey() == null ? "" : entry.getKey().toString().trim();
                Integer limit = entry.getValue() instanceof Number number ? number.intValue() : null;
                if (!name.isEmpty() && limit != null && limit > 0) {
                    limits.put(name.toLowerCase(Locale.ROOT), limit);
                }
            }
        }
        document.set("servers.auth", targets(rawServers, limits, defaultOnline, "auth-server", "auth-servers", "auth"));
        document.set("servers.backend", targets(rawServers, limits, defaultOnline, "backend-server", "backend-servers", "hub"));
        for (String legacyKey : legacyKeys) {
            document.remove("servers." + legacyKey);
        }
        return true;
    }

    private List<Map<String, Object>> targets(
        Map<?, ?> rawServers,
        Map<String, Integer> limits,
        int defaultOnline,
        String singleKey,
        String listKey,
        String fallback
    ) {
        List<String> multiple = new ArrayList<>();
        Object rawList = rawServers.get(listKey);
        if (rawList instanceof Collection<?> collection) {
            for (Object item : collection) {
                if (item != null) {
                    String trimmed = item.toString().trim();
                    if (!trimmed.isEmpty()) {
                        multiple.add(trimmed);
                    }
                }
            }
        }
        List<String> names;
        if (!multiple.isEmpty()) {
            names = multiple;
        } else {
            Object singleRaw = rawServers.get(singleKey);
            String single = singleRaw == null ? "" : singleRaw.toString().trim();
            names = List.of(single.isEmpty() ? fallback : single);
        }
        List<Map<String, Object>> result = new ArrayList<>(names.size());
        Set<String> seen = new HashSet<>();
        for (String name : names) {
            String key = name.toLowerCase(Locale.ROOT);
            if (seen.add(key)) {
                Map<String, Object> target = new LinkedHashMap<>();
                target.put("server", name);
                target.put("online", limits.getOrDefault(key, defaultOnline));
                result.add(target);
            }
        }
        return result;
    }

    static void prepareRuntime(PnAuthYamlConfig yaml) {
        migrateProcessingAnimationDefaults(yaml);
        AuthConfig.migrateLegacyPicoLimboSource(yaml.limbo);
    }

    /** Replaces only known historical presets; user-authored animations remain untouched. */
    private static void migrateProcessingAnimationDefaults(PnAuthYamlConfig yaml) {
        if (yaml.configVersion >= 12) {
            return;
        }
        PnAuthYamlConfig.Ui.ProcessingTitle.Animation animation = yaml.ui.processingTitle.animation;
        PnAuthYamlConfig.Ui.ProcessingTitle.Timings timings = yaml.ui.processingTitle.timings;
        List<String> oldFrames = List.of(
            "<gradient:#d8b4fe:#f0abfc><bold>{text}</bold></gradient>",
            "<gradient:#f0abfc:#c4b5fd><bold>{text}</bold></gradient>",
            "<gradient:#c4b5fd:#d8b4fe><bold>{text}</bold></gradient>"
        );
        if ("FRAMES".equalsIgnoreCase(animation.type) && animation.frames.equals(oldFrames)
            && timings.frameIntervalTicks == 3) {
            animation.type = "GRADIENT";
            animation.colors = List.of("#8b5cf6", "#c084fc", "#38bdf8");
            animation.frameCount = 18;
            timings.frameIntervalTicks = 4;
        }
        if ("GRADIENT".equalsIgnoreCase(animation.type)
            && animation.colors.equals(List.of("#8b5cf6", "#c084fc", "#38bdf8"))
            && animation.frameCount == 18 && timings.frameIntervalTicks == 4) {
            animation.colors = List.of("#7c3aed", "#a855f7", "#ec4899", "#38bdf8", "#7c3aed");
            animation.frameCount = 36;
        }
        if ("GRADIENT".equalsIgnoreCase(animation.type)
            && animation.colors.equals(List.of("#7c3aed", "#a855f7", "#ec4899", "#38bdf8", "#7c3aed"))
            && animation.frameCount == 36 && timings.frameIntervalTicks == 4) {
            animation.colors = List.of("#7c3aed", "#a855f7", "#6366f1", "#38bdf8", "#7c3aed");
            animation.frameCount = 48;
            timings.frameIntervalTicks = 2;
        }
    }
}
