package ru.privatenull.pnauth.display;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.settings.ProcessingTitleSettings;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProcessingTitleAnimationTest {
    @Test
    void rendersConfiguredFramesAndLocalizedTextPlaceholder() {
        ProcessingTitleSettings.Animation settings = new ProcessingTitleSettings.Animation(
                ProcessingTitleSettings.Type.FRAMES,
                List.of(),
                12,
                List.of("<red>{text}.</red>", "<gold>{text}..</gold>")
        );

        assertEquals(
                List.of("<red>ПРОВЕРКА.</red>", "<gold>ПРОВЕРКА..</gold>"),
                ProcessingTitleAnimation.generateFrames("ПРОВЕРКА", settings)
        );
    }

    @Test
    void noneProducesSinglePlainFrame() {
        ProcessingTitleSettings.Animation settings = new ProcessingTitleSettings.Animation(
                ProcessingTitleSettings.Type.NONE,
                List.of(),
                1,
                List.of()
        );
        assertEquals(List.of("Проверка"), ProcessingTitleAnimation.generateFrames("Проверка", settings));
    }

    @Test
    void gradientProducesEveryConfiguredPhaseInsteadOfRotatingDuplicateColors() {
        ProcessingTitleSettings.Animation settings = ProcessingTitleSettings.Animation.defaults();
        List<String> frames = ProcessingTitleAnimation.generateFrames("ПРОВЕРКА", settings);

        assertEquals(48, frames.size());
        assertEquals(48, new HashSet<>(frames).size());
        assertEquals(true, frames.get(0).contains(":-1.0000>"));
    }
}
