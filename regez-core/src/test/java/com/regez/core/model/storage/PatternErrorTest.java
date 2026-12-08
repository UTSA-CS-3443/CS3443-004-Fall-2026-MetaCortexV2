package com.regez.core.model.storage;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Purpose: Tests for PatternError covering validation and whether an
 *          error points at a position.
 */
class PatternErrorTest {

    @Test
    void errorWithIndexReportsHasIndex() {
        assertTrue(new PatternError("Unclosed group", 0).hasIndex());
    }

    @Test
    void errorWithoutIndexReportsNoIndex() {
        assertFalse(new PatternError("Bad flags", PatternError.NO_INDEX).hasIndex());
    }

    @Test
    void rejectsNullDescription() {
        assertThrows(NullPointerException.class, () -> new PatternError(null, 0));
    }

    @Test
    void rejectsIndexBelowNoIndex() {
        assertThrows(IllegalArgumentException.class, () -> new PatternError("Unclosed group", -2));
    }
}
