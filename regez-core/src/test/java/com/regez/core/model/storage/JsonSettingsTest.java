package com.regez.core.model.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

/**
 * Purpose: Tests for JsonSettings covering defaults, simulated
 *          restarts, the home-directory fallback, corrupt files, and
 *          storage that cannot be read or written.
 */
class JsonSettingsTest {

    private static final Path HOME = Path.of(System.getProperty("user.home"));
    private static final String READ_ONLY = "r-xr-xr-x";
    private static final String READ_WRITE = "rwxr-xr-x";

    @TempDir
    Path tempDir;

    @Test
    void freshSettingsHaveDefaults() {
        Settings settings = new JsonSettings(tempDir.resolve("settings.json"));

        assertEquals(0, settings.getLastFlags());
        assertEquals(HOME, settings.getLastFolder());
        assertFalse(settings.isExamplesSeeded());
        assertEquals("light", settings.getTheme());
    }

    @Test
    void settingsSurviveASimulatedRestart() throws IOException {
        Path file = tempDir.resolve("settings.json");
        Path folder = Files.createDirectory(tempDir.resolve("notes"));
        Settings first = new JsonSettings(file);
        first.setLastFlags(Pattern.CASE_INSENSITIVE | Pattern.MULTILINE);
        first.setLastFolder(folder);
        first.setExamplesSeeded(true);
        first.setTheme("dark");

        Settings second = new JsonSettings(file);

        assertEquals(Pattern.CASE_INSENSITIVE | Pattern.MULTILINE, second.getLastFlags());
        assertEquals(folder, second.getLastFolder());
        assertTrue(second.isExamplesSeeded());
        assertEquals("dark", second.getTheme());
    }

    @Test
    void lastFolderFallsBackToHomeWhenItNoLongerExists() throws IOException {
        Path file = tempDir.resolve("settings.json");
        Path folder = Files.createDirectory(tempDir.resolve("gone"));
        new JsonSettings(file).setLastFolder(folder);
        Files.delete(folder);

        assertEquals(HOME, new JsonSettings(file).getLastFolder());
    }

    @Test
    void settingNullFolderClearsIt() throws IOException {
        Path file = tempDir.resolve("settings.json");
        Settings settings = new JsonSettings(file);
        settings.setLastFolder(Files.createDirectory(tempDir.resolve("notes")));

        settings.setLastFolder(null);

        assertEquals(HOME, new JsonSettings(file).getLastFolder());
    }

    @Test
    void rejectsNullTheme() {
        assertThrows(IllegalArgumentException.class, () -> new JsonSettings(tempDir.resolve("settings.json"))
                .setTheme(null));
    }

    @Test
    void corruptFileIsBackedUpAndReplacedWithDefaults() throws IOException {
        Path file = tempDir.resolve("settings.json");
        Files.writeString(file, "not json at all");

        Settings settings = new JsonSettings(file);

        assertEquals("not json at all", Files.readString(tempDir.resolve("settings.json.bak")));
        assertEquals(0, settings.getLastFlags());
        settings.setLastFlags(5);
        assertEquals(5, new JsonSettings(file).getLastFlags());
    }

    @Test
    void settingsWrittenAreVersionedJson() throws IOException {
        Path file = tempDir.resolve("settings.json");
        new JsonSettings(file).setLastFlags(2);

        assertTrue(Files.readString(file).contains("\"schemaVersion\": 1"));
    }

    @Test
    void openingThrowsWhenTheSettingsFileCannotBeRead() throws IOException {
        Path file = Files.createDirectory(tempDir.resolve("settings.json"));
        Files.createFile(file.resolve("blocker"));

        assertThrows(UncheckedIOException.class, () -> new JsonSettings(file));
    }

    @Test
    void openingThrowsWhenTheStorageFolderCannotBeCreated() throws IOException {
        // A regular file where the storage folder should be.
        Path notAFolder = Files.createFile(tempDir.resolve("storage"));

        assertThrows(UncheckedIOException.class, () -> new JsonSettings(notAFolder.resolve("settings.json")));
    }

    @Test
    @DisabledOnOs(value = OS.WINDOWS, disabledReason = "POSIX permissions")
    void openingThrowsWhenAnExistingFileIsInAReadOnlyFolder() throws IOException {
        Path folder = Files.createDirectory(tempDir.resolve("storage"));
        Path file = folder.resolve("settings.json");
        new JsonSettings(file).setLastFlags(2);
        Files.setPosixFilePermissions(folder, PosixFilePermissions.fromString(READ_ONLY));
        try {
            // Root ignores folder permissions, so the scenario cannot be set up.
            assumeFalse(Files.isWritable(folder), "Folder is still writable");

            assertThrows(UncheckedIOException.class, () -> new JsonSettings(file));
        } finally {
            Files.setPosixFilePermissions(folder, PosixFilePermissions.fromString(READ_WRITE));
        }
    }
}
