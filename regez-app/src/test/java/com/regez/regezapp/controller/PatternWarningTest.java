/* *************************************************
 *  Purpose: Tests PatternWarning, which formats a
 *           saved pattern's compile error into the
 *           warning-icon tooltip text (WEL-3).
 ************************************************* */

package com.regez.regezapp.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.regez.core.model.storage.PatternError;
import org.junit.jupiter.api.Test;

class PatternWarningTest {

    /** An error inside the pattern reports the 1-based column. */
    @Test
    void formatErrorInsidePatternIncludesColumn() {
        PatternError error = new PatternError("Illegal character range", 5);

        assertEquals("Illegal character range at character 6", PatternWarning.format(error, 7));
    }

    /** An error at the first character reports column 1. */
    @Test
    void formatErrorAtFirstCharacterReportsColumnOne() {
        PatternError error = new PatternError("Dangling meta character '*'", 0);

        assertEquals("Dangling meta character '*' at character 1", PatternWarning.format(error, 2));
    }

    /** An error on the last character still reports its column. */
    @Test
    void formatErrorOnLastCharacterReportsColumn() {
        PatternError error = new PatternError("Unexpected character", 3);

        assertEquals("Unexpected character at character 4", PatternWarning.format(error, 4));
    }

    /** An error Java places past the last character reads as the end. */
    @Test
    void formatErrorPastLastCharacterSaysEndOfPattern() {
        PatternError error = new PatternError("Unclosed group", 4);

        assertEquals("Unclosed group at the end of the pattern", PatternWarning.format(error, 4));
    }

    /** An error with no position is shown as its description alone. */
    @Test
    void formatErrorWithoutIndexShowsDescriptionOnly() {
        PatternError error = new PatternError("The saved flags are not valid", PatternError.NO_INDEX);

        assertEquals("The saved flags are not valid", PatternWarning.format(error, 3));
    }

    /** A null error is a programming error. */
    @Test
    void formatNullErrorThrows() {
        assertThrows(NullPointerException.class, () -> PatternWarning.format(null, 0));
    }

    /** A null saved pattern is a programming error. */
    @Test
    void describeNullSavedPatternThrows() {
        assertThrows(NullPointerException.class, () -> PatternWarning.describe(null));
    }
}
