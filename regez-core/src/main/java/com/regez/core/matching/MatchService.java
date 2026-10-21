package com.regez.core.matching;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Purpose: Provides regular expression compilation and
 *          matching operations for the RegEz application.
 *          Compiles patterns, finds all matches with
 *          Matcher.find(), and enforces the 10,000
 *          stored-match cap.
 */
public class MatchService {

    private static final String EMPTY_MATCH_LABEL = "(empty match)";

    /**
     * Compiles a regular expression using the specified flags.
     *
     * @param regex the regular expression to compile
     * @param flags bitwise OR of {@link java.util.regex.Pattern} flag
     *              constants (e.g. {@code Pattern.CASE_INSENSITIVE
     *              | Pattern.MULTILINE}), or {@code 0} for defaults
     * @return the compiled Pattern
     * @throws PatternSyntaxException if the regular expression is invalid
     * @throws IllegalArgumentException if flags contains unrecognized bits
     * @see java.util.regex.Pattern#CASE_INSENSITIVE
     * @see java.util.regex.Pattern#MULTILINE
     * @see java.util.regex.Pattern#DOTALL
     * @see java.util.regex.Pattern#COMMENTS
     */
    public Pattern compilePattern(String regex, int flags) {
        int validMask = Pattern.CASE_INSENSITIVE
                | Pattern.MULTILINE
                | Pattern.DOTALL
                | Pattern.UNICODE_CASE
                | Pattern.CANON_EQ
                | Pattern.UNIX_LINES
                | Pattern.LITERAL
                | Pattern.UNICODE_CHARACTER_CLASS
                | Pattern.COMMENTS;
        if ((flags & ~validMask) != 0) {
            throw new IllegalArgumentException("Invalid pattern flags: " + flags);
        }
        return Pattern.compile(regex, flags);
    }

    /**
     * Finds all matches of a regular expression within the provided text.
     * Stores up to 10,000 matches; counts beyond the cap stay exact.
     * Returns an empty result for null or empty patterns.
     * Returns an error result for invalid patterns.
     *
     * @param regex the regular expression to search for
     * @param text the text to search
     * @param flags bitwise OR of {@link java.util.regex.Pattern} flag
     *              constants, or {@code 0} for defaults
     * @return a MatchServiceResult containing matches, count, and any error
     */
    public MatchServiceResult findMatches(String regex, String text, int flags) {
        if (regex == null || regex.isEmpty()) {
            return MatchServiceResult.empty();
        }
        if (text == null) {
            return MatchServiceResult.empty();
        }

        Pattern pattern;
        try {
            pattern = compilePattern(regex, flags);
        } catch (PatternSyntaxException e) {
            return MatchServiceResult.error(e.getDescription(), e.getIndex());
        }

        Matcher matcher = pattern.matcher(text);
        List<MatchInfo> stored = new ArrayList<>();
        long totalCount = 0;
        int maxStored = MatchServiceResult.getMaxStoredMatches();

        while (matcher.find()) {
            totalCount++;
            if (stored.size() < maxStored) {
                int start = matcher.start();
                int end = matcher.end();
                String matched = (start == end) ? EMPTY_MATCH_LABEL : matcher.group();
                stored.add(new MatchInfo(start, end, matched));
            }
        }

        return MatchServiceResult.success(stored, totalCount);
    }
}
