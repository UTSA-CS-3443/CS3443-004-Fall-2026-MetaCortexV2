package com.regez.core.model.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.Optional;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Purpose: Tests for SavedPattern covering null rejection, the
 *          compile warning, and the recorded compile error.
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

    @Test
    void validPatternHasNoError() {
        assertEquals(Optional.empty(), new SavedPattern("ok", "\\d{5}", 0, NOW, NOW).getError());
    }

    @Test
    void emptyPatternHasNoError() {
        assertEquals(Optional.empty(), new SavedPattern("empty", "", 0, NOW, NOW).getError());
    }

    @Test
    void validPatternWithRealFlagsHasNoError() {
        int flags = Pattern.CASE_INSENSITIVE | Pattern.MULTILINE;
        assertEquals(Optional.empty(), new SavedPattern("ok", "^abc$", flags, NOW, NOW).getError());
    }

    @Test
    void errorInsidePatternRecordsDescriptionAndIndex() {
        SavedPattern saved = new SavedPattern("range", "ab[z-a]", 0, NOW, NOW);

        assertEquals(Optional.of(new PatternError("Illegal character range", 5)), saved.getError());
    }

    @Test
    void errorAtFirstCharacterRecordsIndexZero() {
        SavedPattern saved = new SavedPattern("star", "*a", 0, NOW, NOW);

        assertEquals(Optional.of(new PatternError("Dangling meta character '*'", 0)), saved.getError());
    }

    @Test
    void errorJavaReportsPastLastCharacterKeepsThatIndex() {
        SavedPattern saved = new SavedPattern("group", "ab(c", 0, NOW, NOW);

        assertEquals(Optional.of(new PatternError("Unclosed group", 4)), saved.getError());
    }

    @Test
    void undefinedFlagBitsRecordErrorWithoutIndex() {
        SavedPattern saved = new SavedPattern("flags", "abc", 1 << 30, NOW, NOW);

        assertEquals(
                Optional.of(new PatternError(SavedPattern.INVALID_FLAGS_DESCRIPTION, PatternError.NO_INDEX)),
                saved.getError());
    }
}
