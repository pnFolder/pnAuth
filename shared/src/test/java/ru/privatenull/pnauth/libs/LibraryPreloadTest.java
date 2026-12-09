package ru.privatenull.pnauth.libs;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;
import ru.privatenull.pnauth.storage.PasswordFormats;
import ru.privatenull.pnauth.security.password.HashAlgorithm;
import ru.privatenull.pnauth.security.password.LegacyChainStep;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LibraryPreloadTest {
    @Test
    void nothingExtraForDefaultSetup() {
        assertEquals(Set.of(), LibraryPreload.required(HashAlgorithm.PBKDF2, List.of(HashAlgorithm.BCRYPT), List.of()));
    }

    @Test
    void argonFromSettingsOrFromDatabase() {
        Set<Libraries.Lib> argon = Set.of(Libraries.Lib.JNA, Libraries.Lib.ARGON2);
        assertEquals(argon, LibraryPreload.required(HashAlgorithm.ARGON2, List.of(), List.of()));
        assertEquals(argon, LibraryPreload.required(HashAlgorithm.PBKDF2, List.of(HashAlgorithm.ARGON2), List.of()));
    }

    @Test
    void bouncyCastleOnlyForChainsThatNeedIt() {
        String plain = LegacyChainStep.MD5.ordinal() + ";00";
        String whirlpool = LegacyChainStep.SALT.ordinal() + "," + LegacyChainStep.WHIRLPOOL.ordinal() + ";00";
        assertEquals(Set.of(), LibraryPreload.required(HashAlgorithm.PBKDF2, List.of(), List.of(plain, "broken")));
        assertEquals(Set.of(Libraries.Lib.BOUNCYCASTLE),
                LibraryPreload.required(HashAlgorithm.PBKDF2, List.of(), List.of(plain, whirlpool)));
    }

    @Test
    void emptyDatabaseHasNoFormats(@TempDir Path folder) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + folder.resolve("a.db"), "", "")) {
            PasswordFormats formats = PasswordFormats.read("jdbc:sqlite:" + folder.resolve("a.db"), "", "");
            assertEquals(Set.of(), formats.stored());
            assertEquals(List.of(), formats.chains());
        }
    }

    @Test
    void countsDownloadedJars() {
        List<String> lines = new java.util.ArrayList<>();
        List<String> asked = new java.util.ArrayList<>();
        Libraries.use(asked::add);
        try {
            LibraryPreload stage = new LibraryPreload(lines::add, lines::add);
            stage.driver("jdbc:sqlite:a.db");
            stage.rest(Set.of(Libraries.Lib.JNA));
            assertEquals(2, asked.size());
            // Быстрая загрузка проходит молча.
            assertEquals(List.of(), lines);
            stage.rest(Set.of());
        } finally {
            Libraries.use(null);
        }
    }
}
