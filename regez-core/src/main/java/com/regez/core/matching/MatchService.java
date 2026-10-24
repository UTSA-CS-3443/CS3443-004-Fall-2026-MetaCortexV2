package com.regez.core.matching;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Purpose: Provides regular expression compilation and
 *          matching operations for the RegEz application.
 *          Compiles patterns, finds all matches with
 *          Matcher.find(), and enforces the 10,000
 *          stored-match cap. Matching runs through a
 *          TimeoutCharSequence, so a runaway pattern is stopped
 *          after the time limit (2 seconds by default) or when the
 *          caller sets the cancel flag.
 */
public class MatchService {

    private static final String EMPTY_MATCH_LABEL = "(empty match)";

    private static final String COMMON_CAUSES = "Common causes: a repeat inside another repeat, like `(a+)+`; "
            + "alternatives that can match the same text inside a repeat, like `(a|a)*`; "
            + "several wildcards in a row, like `.*.*`. "
            + "Try making the pattern more specific.";

    /** Warning shown when a match runs past the time limit. */
    public static final String TIMEOUT_WARNING = "This pattern took too long and was stopped. " + COMMON_CAUSES;

    /** Warning shown when the regex engine overflows its stack. */
    public static final String TOO_COMPLEX_WARNING =
            "This pattern was too complex to run on this text.\n" + COMMON_CAUSES;

    private final long timeoutMillis;

    /**
     * Constructs a MatchService with the default 2 second time limit.
     */
    public MatchService() {
        this(TimeoutCharSequence.DEFAULT_TIMEOUT_MILLIS);
    }

    /**
     * Constructs a MatchService with a custom time limit. The limit covers
     * the whole search for one call to findMatches, not each individual match.
     *
     * @param timeoutMillis the time limit in milliseconds
     * @throws IllegalArgumentException if timeoutMillis is not positive
     */
    public MatchService(long timeoutMillis) {
        if (timeoutMillis <= 0) {
            throw new IllegalArgumentException("Timeout must be positive: " + timeoutMillis);
        }
        this.timeoutMillis = timeoutMillis;
    }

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
     * @see java.util.regex.Pattern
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
     * Returns a warning result if the match times out or overflows
     * the regex engine's stack.
     *
     * @param regex the regular expression to search for
     * @param text the text to search
     * @param flags bitwise OR of {@link java.util.regex.Pattern} flag
     *              constants, or {@code 0} for defaults
     * @return a MatchServiceResult containing matches, count, and any
     *         error or warning
     */
    public MatchServiceResult findMatches(String regex, String text, int flags) {
        return findMatches(regex, text, flags, new AtomicBoolean());
    }

    /**
     * Same as {@link #findMatches(String, String, int)}, but the caller can
     * set {@code cancelFlag} from any thread to stop the match in progress.
     * A cancelled match returns a result whose
     * {@link MatchServiceResult#isCancelled()} is true, with no matches.
     * The flag is never reset here: once set, every call that shares it
     * is cancelled, so callers should use a fresh flag for each match.
     *
     * @param regex the regular expression to search for
     * @param text the text to search
     * @param flags bitwise OR of {@link java.util.regex.Pattern} flag
     *              constants, or {@code 0} for defaults
     * @param cancelFlag set to true to cancel the match
     * @return a MatchServiceResult containing matches, count, and any
     *         error or warning
     * @throws IllegalArgumentException if cancelFlag is null
     */
    public MatchServiceResult findMatches(String regex, String text, int flags, AtomicBoolean cancelFlag) {
        if (cancelFlag == null) {
            throw new IllegalArgumentException("Cancel flag must not be null");
        }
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
        } catch (IllegalArgumentException e) {
            return MatchServiceResult.error(e.getMessage(), -1);
        }

        Matcher matcher = pattern.matcher(new TimeoutCharSequence(text, timeoutMillis, cancelFlag));
        List<MatchInfo> stored = new ArrayList<>();
        long totalCount = 0;
        int maxStored = MatchServiceResult.getMaxStoredMatches();

        try {
            while (matcher.find()) {
                totalCount++;
                if (stored.size() < maxStored) {
                    int start = matcher.start();
                    int end = matcher.end();
                    String matched = (start == end) ? EMPTY_MATCH_LABEL : matcher.group();
                    stored.add(new MatchInfo(start, end, matched));
                }
            }
        } catch (MatchTimeoutException e) {
            return MatchServiceResult.warning(TIMEOUT_WARNING);
        } catch (CancellationException e) {
            return MatchServiceResult.cancelled();
        } catch (StackOverflowError e) {
            return MatchServiceResult.warning(TOO_COMPLEX_WARNING);
        }

        return MatchServiceResult.success(stored, totalCount);
    }
}
