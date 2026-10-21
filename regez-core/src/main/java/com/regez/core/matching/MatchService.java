package com.regez.core.matching;

import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Purpose: Provides regular expression compilation and
 *          matching operations for the RegEz application.
 */
public interface MatchService {

    /**
     * Compiles a regular expression using the specified flags.
     *
     * @param regex the regular expression to compile
     * @param flags the Java Pattern flags to apply
     * @return the compiled Pattern
     * @throws PatternSyntaxException if the regular expression is invalid
     * @throws IllegalArgumentException if the flags are invalid
     */
    Pattern compilePattern(String regex, int flags);

    /**
     * Finds all matches of a regular expression within the provided text.
     * Stores up to 10,000 matches; counts beyond the cap stay exact.
     * Returns an empty result for null or empty patterns.
     * Returns an error result for invalid patterns.
     *
     * @param regex the regular expression to search for
     * @param text the text to search
     * @param flags the Java Pattern flags to apply
     * @return a MatchServiceResult containing matches, count, and any error
     */
    MatchServiceResult findMatches(String regex, String text, int flags);
}
