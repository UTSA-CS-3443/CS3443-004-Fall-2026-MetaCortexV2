package com.regez.core.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StubPatternStoreTest {

    @Test
    void savesAndRetrievesPattern() {
        PatternStore store = new StubPatternStore();

        store.savePattern("TestPattern", "\\d+");

        assertEquals("\\d+", store.getPattern("TestPattern"));
        assertTrue(store.getSavedPatternNames().contains("TestPattern"));
    }

    @Test
    void deletesSavedPattern() {
        PatternStore store = new StubPatternStore();

        store.savePattern("Temporary", "abc");
        store.deletePattern("Temporary");

        assertFalse(store.getSavedPatternNames().contains("Temporary"));
    }
}
