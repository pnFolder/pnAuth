package ru.privatenull.pnauth.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.files.FiguresFile;
import ru.privatenull.pnauth.message.Figures;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FiguresFileTest {
    private final FiguresFile active = Config.FIGURES;

    @AfterEach
    void restore() {
        Config.FIGURES = active;
    }

    @Test
    void defaultFiguresCanBeDrawn() {
        assertDoesNotThrow(() -> new FiguresFile().check());
    }

    @Test
    void ownAndDisabledFiguresFollowTheRule() {
        FiguresFile file = new FiguresFile();
        file.FIGURES.values().forEach(figure -> figure.ENABLED = false);
        FiguresFile.Figure own = new FiguresFile.Figure();
        own.SHAPE = List.of("X.X", ".e.");
        file.FIGURES.put("Mine", own);
        file.check();
        Config.FIGURES = file;

        LocalDate today = LocalDate.of(2026, 1, 1);
        assertEquals("mine", Figures.pick("random", "Alex", UUID.randomUUID(), 1, today).id());
        assertEquals("cat", Figures.pick("cat", "Alex", UUID.randomUUID(), 1, today).id(), "named figures work even if disabled");
        assertEquals(List.of("dragon"), Figures.unknown("cat, dragon"));
    }

    @Test
    void rejectsFiguresThatCannotBeDrawn() {
        FiguresFile uneven = new FiguresFile();
        uneven.FIGURES.get("cat").SHAPE = List.of("XXX", "X");
        assertThrows(IllegalArgumentException.class, uneven::check);

        FiguresFile reserved = new FiguresFile();
        reserved.FIGURES.put("random", reserved.FIGURES.get("cat"));
        assertThrows(IllegalArgumentException.class, reserved::check);

        FiguresFile nothing = new FiguresFile();
        nothing.FIGURES.values().forEach(figure -> figure.ENABLED = false);
        assertThrows(IllegalArgumentException.class, nothing::check);
    }
}
