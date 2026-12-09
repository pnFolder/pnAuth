package ru.privatenull.pnauth.libs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class LibrariesTest {
    @AfterEach
    void reset() {
        Libraries.use(null);
    }

    @Test
    void withoutLoaderNothingHappens() {
        Libraries.ensure(Libraries.Lib.MYSQL);
        Libraries.ensureJdbc("jdbc:mysql://localhost/db");
    }

    @Test
    void jdbcUrlChoosesTheDriver() {
        assertEquals(Libraries.Lib.SQLITE, Libraries.forJdbcUrl("jdbc:sqlite:data.db").orElseThrow());
        assertEquals(Libraries.Lib.MYSQL, Libraries.forJdbcUrl("jdbc:mysql://h/db").orElseThrow());
        assertEquals(Libraries.Lib.MARIADB, Libraries.forJdbcUrl("JDBC:MARIADB://h/db").orElseThrow());
        assertEquals(Libraries.Lib.H2, Libraries.forJdbcUrl("jdbc:h2:./db").orElseThrow());
        assertEquals(Libraries.Lib.POSTGRESQL, Libraries.forJdbcUrl("jdbc:postgresql://h/db").orElseThrow());
        assertTrue(Libraries.forJdbcUrl("jdbc:oracle:thin:@x").isEmpty());
        assertTrue(Libraries.forJdbcUrl(null).isEmpty());
    }

    @Test
    void everyJarOfALibraryIsLoadedOnceOnly() {
        List<String> loaded = new ArrayList<>();
        Libraries.use(loaded::add);
        Libraries.ensure(Libraries.Lib.MONGODB);
        Libraries.ensure(Libraries.Lib.MONGODB);
        Libraries.ensureJdbc("jdbc:sqlite:a.db");
        Libraries.ensureJdbc("jdbc:sqlite:b.db");
        assertEquals(5, loaded.size());
        assertTrue(loaded.contains("org.mongodb:bson-record-codec:5.2.1"));
        assertEquals(1, loaded.stream().filter(item -> item.startsWith("org.xerial:")).count());
    }

    @Test
    void failedDownloadExplainsWhatToDoAndIsRetried() {
        int[] calls = {0};
        Libraries.use(coordinates -> {
            if (calls[0]++ == 0) {
                throw new IllegalStateException("нет сети");
            }
        });
        IllegalStateException failure = assertThrows(IllegalStateException.class,
            () -> Libraries.ensure(Libraries.Lib.JNA));
        assertTrue(failure.getMessage().contains("JNA") && failure.getMessage().contains("нет сети"));
        Libraries.ensure(Libraries.Lib.JNA);
        assertEquals(2, calls[0]);
    }

    @Test
    void everyCoordinateIsAWellFormedMavenArtifact() {
        for (Libraries.Lib lib : Libraries.Lib.values()) {
            assertFalse(lib.coordinates().isEmpty());
            for (String coordinates : lib.coordinates()) {
                assertEquals(3, coordinates.split(":").length, coordinates);
            }
        }
    }
}
