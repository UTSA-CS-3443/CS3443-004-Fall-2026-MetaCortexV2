/* *************************************************
 *  Purpose: Builds the tooltip text for the warning
 *           icon shown beside a saved pattern that
 *           does not compile (WEL-3).
 ************************************************* */

package com.regez.regezapp.welcome;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Describes why a saved pattern fails to compile, in words suitable for
 * a tooltip. SavedPattern only records that a pattern is invalid; this
 * recovers the reason for display.
 */
final class PatternWarning {

    /** Shown when the stored flags contain bits Pattern does not accept. */
    static final String UNKNOWN_FLAGS_MESSAGE = "The saved flags are not valid";

    private PatternWarning() {}

    /**
     * Compiles the pattern with its flags and describes any failure.
     *
     * @param pattern the regular expression text
     * @param flags the Java Pattern flags saved with it
     * @return the error description, or empty if the pattern compiles
     * @throws NullPointerException if pattern is null
     */
    static Optional<String> describe(String pattern, int flags) {
        Objects.requireNonNull(pattern, "pattern");
        try {
            Pattern.compile(pattern, flags);
            return Optional.empty();
        } catch (PatternSyntaxException e) {
            return Optional.of(formatSyntaxError(e, pattern.length()));
        } catch (IllegalArgumentException e) {
            // Pattern.compile throws this only for undefined flag bits.
            return Optional.of(UNKNOWN_FLAGS_MESSAGE);
        }
    }

    /**
     * Formats a syntax error as its description plus where it occurred.
     * Java reports errors such as an unclosed group at an index equal to
     * the pattern length, which is past the last character, so that case
     * reads "at the end of the pattern".
     *
     * @param error the exception from Pattern.compile
     * @param patternLength the length of the pattern that failed
     * @return text such as "Dangling meta character '*' at character 1"
     */
    private static String formatSyntaxError(PatternSyntaxException error, int patternLength) {
        int index = error.getIndex();
        if (index < 0) {
            return error.getDescription();
        }
        if (index >= patternLength) {
            return error.getDescription() + " at the end of the pattern";
        }
        return error.getDescription() + " at character " + (index + 1);
    }
}
