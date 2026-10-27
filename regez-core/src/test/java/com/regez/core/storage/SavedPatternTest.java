package com.regez.core.storage;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;

/**
 * Purpose: Tests for SavedPattern covering null rejection and the
 *          compile warning.
 */
class SavedPatternTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void rejectsNullName() {
        assertThrows(NullPointerException.class, () -> new SavedPattern(null, "a", 0, NOW, NOW));
    }

    @Test
    void rejectsNullPattern() {
        assertThrows(NullPointerException.class, () -> new SavedPattern("n", null, 0, NOW, NOW));
    }

    @Test
    void rejectsNullCreated() {
        assertThrows(NullPointerException.class, () -> new SavedPattern("n", "a", 0, null, NOW));
    }

    @Test
    void rejectsNullUpdated() {
        assertThrows(NullPointerException.class, () -> new SavedPattern("n", "a", 0, NOW, null));
    }

    @Test
    void warnsOnlyWhenThePatternDoesNotCompile() {
        assertFalse(new SavedPattern("ok", "\\d+", 0, NOW, NOW).hasWarning());
        assertTrue(new SavedPattern("bad", "(", 0, NOW, NOW).hasWarning());
    }
}
