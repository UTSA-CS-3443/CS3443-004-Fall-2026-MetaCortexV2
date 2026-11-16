/* *************************************************
 *  Purpose: Tests PatternWarning, which builds the
 *           warning-icon tooltip text for saved
 *           patterns that do not compile (WEL-3).
 ************************************************* */

package com.regez.regezapp.welcome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class PatternWarningTest {

    /** A pattern that compiles has no warning. */
    @Test
    void describeValidPatternReturnsEmpty() {
        assertTrue(PatternWarning.describe("\\d{5}", 0).isEmpty());
    }

    /** An empty pattern compiles, so it has no warning. */
    @Test
    void describeEmptyPatternReturnsEmpty() {
        assertTrue(PatternWarning.describe("", 0).isEmpty());
    }

    /** A valid pattern with real flags has no warning. */
    @Test
    void describeValidPatternWithFlagsReturnsEmpty() {
        int flags = Pattern.CASE_INSENSITIVE | Pattern.MULTILINE;
        assertTrue(PatternWarning.describe("^abc$", flags).isEmpty());
    }

    /** A syntax error inside the pattern reports the 1-based column. */
    @Test
    void describeSyntaxErrorIncludesDescriptionAndColumn() {
        Optional<String> warning = PatternWarning.describe("ab[z-a]", 0);

        assertEquals(Optional.of("Illegal character range at character 6"), warning);
    }

    /** An error Java places past the last character reads as the end. */
    @Test
    void describeErrorPastLastCharacterSaysEndOfPattern() {
        Optional<String> warning = PatternWarning.describe("ab(c", 0);

        assertEquals(Optional.of("Unclosed group at the end of the pattern"), warning);
    }

    /** An error at the start of the pattern reports column 1. */
    @Test
    void describeErrorAtFirstCharacterReportsColumnOne() {
        Optional<String> warning = PatternWarning.describe("*a", 0);

        assertEquals(Optional.of("Dangling meta character '*' at character 1"), warning);
    }

    /** Unknown flag bits make Pattern.compile fail without a position. */
    @Test
    void describeUnknownFlagBitsReportsFlagError() {
        Optional<String> warning = PatternWarning.describe("abc", 1 << 30);

        assertEquals(Optional.of(PatternWarning.UNKNOWN_FLAGS_MESSAGE), warning);
    }

    /** A null pattern is a programming error, not a saved-pattern warning. */
    @Test
    void describeNullPatternThrows() {
        assertThrows(NullPointerException.class, () -> PatternWarning.describe(null, 0));
    }
}
