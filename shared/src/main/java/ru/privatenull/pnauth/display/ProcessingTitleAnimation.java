package ru.privatenull.pnauth.display;

import ru.privatenull.pnauth.config.settings.ProcessingTitleSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Generates animated MiniMessage gradient title frames for smooth visual feedback during password verification.
 */
public final class ProcessingTitleAnimation {
    private ProcessingTitleAnimation() {
    }

    public static List<String> generateFrames(String text, ProcessingTitleSettings.Animation settings) {
        if (settings.type() == ProcessingTitleSettings.Type.NONE) {
            return List.of(text);
        }
        if (settings.type() == ProcessingTitleSettings.Type.FRAMES) {
            List<String> configured = settings.frames();
            List<String> result = new ArrayList<>(configured.size());
            for (String frame : configured) {
                result.add(frame.replace("{text}", text));
            }
            return List.copyOf(result);
        }
        List<String> colors = settings.colors().size() >= 2
            ? settings.colors()
            : List.of("#ff4ecd", "#8b5cf6", "#38bdf8");
        int count = Math.max(1, settings.frameCount());
        List<String> frames = new ArrayList<>(count);
        String palette = String.join(":", colors);
        for (int i = 0; i < count; i++) {
            double phase = -1.0 + (2.0 * i / count);
            frames.add("<gradient:" + palette + ":" + String.format(Locale.ROOT, "%.4f", phase) + "><bold>" + text + "</bold></gradient>");
        }
        return List.copyOf(frames);
    }
}
