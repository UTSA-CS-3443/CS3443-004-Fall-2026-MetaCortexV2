/* *************************************************
 *  Purpose: Formats the compile error a saved pattern
 *           carries into tooltip text for its warning
 *           icon (WEL-3).
 ************************************************* */

package com.regez.regezapp.controller;

import com.regez.core.model.storage.PatternError;
import com.regez.core.model.storage.SavedPattern;
import java.util.Objects;
import java.util.Optional;

/**
 * Turns a saved pattern's compile error into words suitable for a
 * tooltip. Core finds the error; this class only formats it.
 */
public final class PatternWarning {

    private PatternWarning() {}

    /**
     * Describes why a saved pattern does not compile.
     *
     * @param saved the saved pattern
     * @return the tooltip text, or empty if the pattern compiles
     * @throws NullPointerException if saved is null
     */
    public static Optional<String> describe(SavedPattern saved) {
        Objects.requireNonNull(saved, "saved");
        return saved.getError().map(error -> format(error, saved.getPattern().length()));
    }

    /**
     * Formats an error as its description plus where it occurred. Java
     * reports errors such as an unclosed group at an index equal to the
     * pattern length, which is past the last character, so that case
     * reads "at the end of the pattern".
     *
     * @param error the compile error
     * @param patternLength the length of the pattern that failed
     * @return text such as "Dangling meta character '*' at character 1"
     * @throws NullPointerException if error is null
     */
    static String format(PatternError error, int patternLength) {
        Objects.requireNonNull(error, "error");
        if (!error.hasIndex()) {
            return error.description();
        }
        if (error.index() >= patternLength) {
            return error.description() + " at the end of the pattern";
        }
        return error.description() + " at character " + (error.index() + 1);
    }
}
