package com.regez.core.model.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Purpose: Tests for StorageLocation's per-platform directory choice.
 */
class StorageLocationTest {

    @Test
    void macAndLinuxUseDotRegezInHome() {
        assertEquals(Path.of("/Users/kay", ".regez"), StorageLocation.resolve("Mac OS X", null, "/Users/kay"));
        assertEquals(Path.of("/home/kay", ".regez"), StorageLocation.resolve("Linux", "ignored", "/home/kay"));
    }

    @Test
    void windowsUsesAppDataRegEz() {
        assertEquals(
                Path.of("C:\\Users\\kay\\AppData\\Roaming").resolve("RegEz"),
                StorageLocation.resolve("Windows 11", "C:\\Users\\kay\\AppData\\Roaming", "C:\\Users\\kay"));
    }

    @Test
    void windowsWithoutAppDataFallsBackToRoamingUnderHome() {
        assertEquals(Path.of("/h", "AppData", "Roaming", "RegEz"), StorageLocation.resolve("Windows 10", null, "/h"));
    }
}
