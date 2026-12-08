package com.regez.core.model.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Purpose: Contract test keeping InMemorySettings' defaults in step
 *          with JsonSettings', so the in-memory fallback behaves like
 *          a fresh settings file.
 */
class SettingsDefaultsContractTest {

    private static final String SETTINGS_FILE = "settings.json";
    private static final String MISSING_FOLDER = "missing";

    @TempDir
    Path tempDir;

    @Test
    void freshInMemorySettingsMatchFreshJsonSettings() {
        Settings json = new JsonSettings(tempDir.resolve(SETTINGS_FILE));
        Settings memory = new InMemorySettings();

        assertEquals(json.getLastFlags(), memory.getLastFlags());
        assertEquals(json.getLastFolder(), memory.getLastFolder());
        assertEquals(json.isExamplesSeeded(), memory.isExamplesSeeded());
        assertEquals(json.getTheme(), memory.getTheme());
    }

    @Test
    void missingLastFolderFallsBackToSameFolderInBoth() {
        Path missing = tempDir.resolve(MISSING_FOLDER);
        Settings json = new JsonSettings(tempDir.resolve(SETTINGS_FILE));
        Settings memory = new InMemorySettings();

        json.setLastFolder(missing);
        memory.setLastFolder(missing);

        assertEquals(json.getLastFolder(), memory.getLastFolder());
    }
}
