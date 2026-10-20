package com.regez.core.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class StubSettingsTest {

    @Test
    void savesAndRetrievesFlags() {
        Settings settings = new StubSettings();

        settings.setLastFlags(2);

        assertEquals(2, settings.getLastFlags());
    }

    @Test
    void savesAndRetrievesFolder() {
        Settings settings = new StubSettings();

        Path folder = Path.of("test-folder");

        settings.setLastFolder(folder);

        assertEquals(folder, settings.getLastFolder());
    }
}
