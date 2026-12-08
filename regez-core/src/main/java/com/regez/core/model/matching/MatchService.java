package com.regez.core.model.matching;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Purpose: Provides regular expression compilation and
 *          matching operations for the RegEz application.
 *          Compiles patterns, finds all matches with
 *          Matcher.find(), tests a single string for a match,
 *          and enforces the 10,000 stored-match cap. Matching
 *          runs through a TimeoutCharSequence, so a runaway
 *          pattern is stopped when its time limit passes or the
 *          caller sets the cancel flag. findMatches uses this
 *          service's limit (2 seconds by default); testMatch
 *          uses the limit its caller passes in.
 */
public class MatchService {

    private static final String EMPTY_MATCH_LABEL = "(empty match)";

    /** Starting size of the position arrays; they double as matches are found. */
    private static final int INITIAL_POSITION_CAPACITY = 1024;

    /** Largest array size the JVM reliably allocates. */
    private static final int MAX_POSITION_CAPACITY = Integer.MAX_VALUE - 8;

    private static final String COMMON_CAUSES = "Common causes: a repeat inside another repeat, like `(a+)+\\1$`; "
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
     * Returns the time limit findMatches applies to each call. testMatch
     * does not use it; callers that spread one budget over several
     * testMatch calls read it here to size that budget.
     *
     * @return the time limit in milliseconds
     */
    public long getTimeoutMillis() {
        return timeoutMillis;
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
        return findMatches(regex, text, flags, new AtomicBoolean(), false);
    }

    /**
     * Compiles a regular expression and finds all its matches within the
     * provided text, in one call. Callers outside regez-core use this
     * overload so they never compile a Pattern or catch its exceptions
     * themselves. Returns an empty result for a null or empty pattern,
     * since an empty pattern would otherwise match at every position
     * (WS-14). Returns an error result carrying Java's description and
     * position for an invalid pattern, so the caller can show a caret
     * under the error (WS-13); the position is -1 when Java gives none
     * or the flags are invalid. Otherwise behaves like
     * {@link #findMatches(Pattern, String, AtomicBoolean, boolean)}.
     *
     * @param regex the regular expression to search for
     * @param text the text to search
     * @param flags bitwise OR of {@link java.util.regex.Pattern} flag
     *              constants, or {@code 0} for defaults
     * @param cancelFlag set to true to cancel the match
     * @param recordAllPositions true to record every match's position,
     *        available from MatchServiceResult.getAllPositions()
     * @return a MatchServiceResult containing matches, count, and any
     *         error or warning
     * @throws IllegalArgumentException if cancelFlag is null
     */
    public MatchServiceResult findMatches(
            String regex, String text, int flags, AtomicBoolean cancelFlag, boolean recordAllPositions) {
        if (cancelFlag == null) {
            throw new IllegalArgumentException("Cancel flag must not be null");
        }
        if (regex == null || regex.isEmpty()) {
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

        return findMatches(pattern, text, cancelFlag, recordAllPositions);
    }

    /**
     * Finds all matches of a pre-compiled pattern within the provided
     * text. Use this overload when the same pattern is applied to
     * many texts in a loop to avoid redundant compilation.
     *
     * @param pattern the compiled regular expression
     * @param text the text to search
     * @param cancelFlag set to true to cancel the match
     * @return a MatchServiceResult containing matches, count, and
     *         any error or warning
     * @throws IllegalArgumentException if pattern or cancelFlag is
     *         null
     */
    public MatchServiceResult findMatches(Pattern pattern, String text, AtomicBoolean cancelFlag) {
        return findMatches(pattern, text, cancelFlag, false);
    }

    /**
     * Finds all matches of a pre-compiled pattern within the provided
     * text, optionally recording the position of every match. The
     * stored match list stays capped at 10,000 either way; recorded
     * positions cover all matches, so the content view can highlight
     * matches past the cap (WS-21, WS-33). Recording costs two ints per
     * match, so only ask for it for the text on screen, not for every
     * file in a folder scan.
     *
     * @param pattern the compiled regular expression
     * @param text the text to search
     * @param cancelFlag set to true to cancel the match
     * @param recordAllPositions true to record every match's position,
     *        available from MatchServiceResult.getAllPositions()
     * @return a MatchServiceResult containing matches, count, and
     *         any error or warning
     * @throws IllegalArgumentException if pattern or cancelFlag is
     *         null
     */
    public MatchServiceResult findMatches(
            Pattern pattern, String text, AtomicBoolean cancelFlag, boolean recordAllPositions) {
        if (pattern == null) {
            throw new IllegalArgumentException("Pattern must not be null");
        }
        if (cancelFlag == null) {
            throw new IllegalArgumentException("Cancel flag must not be null");
        }
        if (text == null) {
            return MatchServiceResult.empty();
        }

        Matcher matcher = pattern.matcher(new TimeoutCharSequence(text, timeoutMillis, cancelFlag));
        return runGuarded(() -> collectMatches(matcher, recordAllPositions), MatchService::abortedResult);
    }

    /**
     * Tests one string against a pre-compiled pattern and reports
     * whether it matched. A timeout, stack overflow, or cancel is
     * reported as an outcome rather than thrown. The time limit is
     * the caller's, not this service's, so a caller testing several
     * strings can spread one budget across them.
     *
     * @param pattern the compiled regular expression
     * @param input the string to test
     * @param mode a match anywhere in the string, or of the whole string
     * @param timeoutMillis the time limit for this one test, in milliseconds
     * @param cancelFlag set to true to cancel the match
     * @return how the match ended
     * @throws IllegalArgumentException if pattern, input, mode, or
     *         cancelFlag is null, or timeoutMillis is not positive
     */
    public MatchOutcome testMatch(
            Pattern pattern, String input, MatchMode mode, long timeoutMillis, AtomicBoolean cancelFlag) {
        if (pattern == null) {
            throw new IllegalArgumentException("Pattern must not be null");
        }
        if (input == null) {
            throw new IllegalArgumentException("Input must not be null");
        }
        if (mode == null) {
            throw new IllegalArgumentException("Match mode must not be null");
        }
        Matcher matcher = pattern.matcher(new TimeoutCharSequence(input, timeoutMillis, cancelFlag));
        // An empty input never reaches charAt(), so it would not notice the flag on its own.
        if (cancelFlag.get()) {
            return MatchOutcome.CANCELLED;
        }
        return runGuarded(
                () -> isMatch(matcher, mode) ? MatchOutcome.MATCHED : MatchOutcome.NOT_MATCHED, outcome -> outcome);
    }

    /**
     * Runs a match and converts every way TimeoutCharSequence or the
     * regex engine can cut it short into a value. All matching goes
     * through here so there is one place to update when a new way of
     * stopping a match is added.
     *
     * @param <T> the caller's result type
     * @param match the match to run
     * @param onAborted builds the result from TIMED_OUT, TOO_COMPLEX,
     *        or CANCELLED when the match does not finish
     * @return the match's own result, or the result built by onAborted
     */
    private static <T> T runGuarded(Supplier<T> match, Function<MatchOutcome, T> onAborted) {
        try {
            return match.get();
        } catch (MatchTimeoutException e) {
            return onAborted.apply(MatchOutcome.TIMED_OUT);
        } catch (CancellationException e) {
            return onAborted.apply(MatchOutcome.CANCELLED);
        } catch (StackOverflowError e) {
            return onAborted.apply(MatchOutcome.TOO_COMPLEX);
        }
    }

    /**
     * Builds the findMatches result for a search that was cut short.
     *
     * @param outcome TIMED_OUT, TOO_COMPLEX, or CANCELLED
     * @return a cancelled result, or a warning result for the other two
     */
    private static MatchServiceResult abortedResult(MatchOutcome outcome) {
        if (outcome == MatchOutcome.CANCELLED) {
            return MatchServiceResult.cancelled();
        }
        return MatchServiceResult.warning(outcome.warning());
    }

    /**
     * Applies the pattern to the matcher's input in the given mode.
     *
     * @param matcher the matcher over the input
     * @param mode a match anywhere in the input, or of the whole input
     * @return true if the pattern matched
     */
    private static boolean isMatch(Matcher matcher, MatchMode mode) {
        return mode == MatchMode.FULL_MATCH ? matcher.matches() : matcher.find();
    }

    /**
     * Walks every match of the matcher, storing up to the cap and
     * optionally recording every position. Lets the exceptions that
     * stop a runaway match pass through to runGuarded.
     *
     * @param matcher the matcher over the text
     * @param recordAllPositions true to record every match's position
     * @return the successful result
     */
    private static MatchServiceResult collectMatches(Matcher matcher, boolean recordAllPositions) {
        List<MatchInfo> stored = new ArrayList<>();
        long totalCount = 0;
        int maxStored = MatchServiceResult.getMaxStoredMatches();
        int[] starts = recordAllPositions ? new int[INITIAL_POSITION_CAPACITY] : null;
        int[] ends = recordAllPositions ? new int[INITIAL_POSITION_CAPACITY] : null;

        while (matcher.find()) {
            int start = matcher.start();
            int end = matcher.end();
            if (recordAllPositions) {
                // The count is never past the arrays' capacity, which
                // grownCapacity keeps within int range, so this cast
                // is exact.
                int index = (int) totalCount;
                if (index == starts.length) {
                    int grown = grownCapacity(starts.length);
                    starts = Arrays.copyOf(starts, grown);
                    ends = Arrays.copyOf(ends, grown);
                }
                starts[index] = start;
                ends[index] = end;
            }
            totalCount++;
            if (stored.size() < maxStored) {
                String matched = (start == end) ? EMPTY_MATCH_LABEL : matcher.group();
                stored.add(new MatchInfo(start, end, matched));
            }
        }

        if (recordAllPositions) {
            int count = (int) totalCount;
            MatchPositions positions = new MatchPositions(Arrays.copyOf(starts, count), Arrays.copyOf(ends, count));
            return MatchServiceResult.success(stored, positions);
        }
        return MatchServiceResult.success(stored, totalCount);
    }

    /**
     * Doubles a position array's capacity, stopping at the largest array
     * size the JVM can allocate.
     *
     * @param current the current capacity
     * @return the new capacity, larger than current
     * @throws OutOfMemoryError if current is already the largest size
     */
    private static int grownCapacity(int current) {
        if (current >= MAX_POSITION_CAPACITY) {
            throw new OutOfMemoryError("Too many matches to record their positions");
        }
        return (int) Math.min((long) current * 2, MAX_POSITION_CAPACITY);
    }
}
