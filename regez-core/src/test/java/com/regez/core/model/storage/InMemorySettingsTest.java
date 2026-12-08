package com.regez.core.model.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Purpose: Tests for InMemorySettings covering defaults, round
 *          trips, the home-directory fallback, and null themes.
 */
class InMemorySettingsTest {

    private static final Path HOME = Path.of(System.getProperty("user.home"));

    @TempDir
    Path tempDir;

    @Test
    void freshSettingsHaveDefaults() {
        Settings settings = new InMemorySettings();

        assertEquals(0, settings.getLastFlags());
        assertEquals(HOME, settings.getLastFolder());
        assertFalse(settings.isExamplesSeeded());
        assertEquals("light", settings.getTheme());
    }

    @Test
    void setValuesAreReturnedByGetters() throws IOException {
        Path folder = Files.createDirectory(tempDir.resolve("notes"));
        Settings settings = new InMemorySettings();

        settings.setLastFlags(Pattern.CASE_INSENSITIVE | Pattern.MULTILINE);
        settings.setLastFolder(folder);
        settings.setExamplesSeeded(true);
        settings.setTheme("dark");

        assertEquals(Pattern.CASE_INSENSITIVE | Pattern.MULTILINE, settings.getLastFlags());
        assertEquals(folder, settings.getLastFolder());
        assertTrue(settings.isExamplesSeeded());
        assertEquals("dark", settings.getTheme());
    }

    @Test
    void lastFolderFallsBackToHomeWhenItNoLongerExists() throws IOException {
        Path folder = Files.createDirectory(tempDir.resolve("gone"));
        Settings settings = new InMemorySettings();
        settings.setLastFolder(folder);
        Files.delete(folder);

        assertEquals(HOME, settings.getLastFolder());
    }

    @Test
    void clearingLastFolderFallsBackToHome() throws IOException {
        Path folder = Files.createDirectory(tempDir.resolve("notes"));
        Settings settings = new InMemorySettings();
        settings.setLastFolder(folder);

        settings.setLastFolder(null);

        assertEquals(HOME, settings.getLastFolder());
    }

    @Test
    void nullThemeIsRejectedAndKeepsThePreviousTheme() {
        Settings settings = new InMemorySettings();
        settings.setTheme("dark");

        assertThrows(IllegalArgumentException.class, () -> settings.setTheme(null));
        assertEquals("dark", settings.getTheme());
    }
}
