package com.regez.core.matching;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Provides regular expression compilation and matching operations.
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
     *
     * @param regex the regular expression to search for
     * @param text the text to search
     * @param flags the Java Pattern flags to apply
     * @return a list of match results, or an empty list if no matches are found
     * @throws PatternSyntaxException if the regular expression is invalid
     * @throws IllegalArgumentException if the flags are invalid
     */
    List<MatchResult> findMatches(String regex, String text, int flags);
}
