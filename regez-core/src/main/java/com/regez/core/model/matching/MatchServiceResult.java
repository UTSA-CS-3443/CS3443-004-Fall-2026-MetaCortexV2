package com.regez.core.model.matching;

import java.util.Collections;
import java.util.List;

/**
 * Purpose: Holds the result of a match operation, including
 *          the stored matches, total count, and any error info.
 */
public class MatchServiceResult {

    private static final int MAX_STORED_MATCHES = 10_000;

    private final List<MatchInfo> matches;
    private final long totalCount;
    private final MatchPositions allPositions;
    private final String errorDescription;
    private final int errorIndex;
    private final String warning;
    private final boolean cancelled;

    private MatchServiceResult(
            List<MatchInfo> matches,
            long totalCount,
            MatchPositions allPositions,
            String errorDescription,
            int errorIndex,
            String warning,
            boolean cancelled) {
        this.matches = matches;
        this.totalCount = totalCount;
        this.allPositions = allPositions;
        this.errorDescription = errorDescription;
        this.errorIndex = errorIndex;
        this.warning = warning;
        this.cancelled = cancelled;
    }

    /**
     * Creates a successful result with matches and a total count.
     *
     * @param matches the list of matches to store
     * @param totalCount the exact total match count
     * @return a success result
     * @throws IllegalArgumentException if matches is null, totalCount is
     *         negative, or totalCount is less than the stored match count
     */
    public static MatchServiceResult success(List<MatchInfo> matches, long totalCount) {
        if (matches == null) {
            throw new IllegalArgumentException("Matches list must not be null");
        }
        if (totalCount < 0) {
            throw new IllegalArgumentException("Total count must not be negative");
        }
        if (totalCount < matches.size()) {
            throw new IllegalArgumentException("Total count must not be less than stored matches: " + totalCount);
        }
        return new MatchServiceResult(List.copyOf(matches), totalCount, null, null, -1, null, false);
    }

    /**
     * Creates a successful result that also carries the position of
     * every match, including those past the stored-match cap. The total
     * count is the number of positions.
     *
     * @param matches the list of matches to store
     * @param allPositions the position of every match, in find() order
     * @return a success result
     * @throws IllegalArgumentException if matches or allPositions is null,
     *         or the stored matches are not the first positions
     */
    public static MatchServiceResult success(List<MatchInfo> matches, MatchPositions allPositions) {
        if (matches == null) {
            throw new IllegalArgumentException("Matches list must not be null");
        }
        if (allPositions == null) {
            throw new IllegalArgumentException("Positions must not be null");
        }
        if (allPositions.size() < matches.size()) {
            throw new IllegalArgumentException("Positions must include every stored match");
        }
        for (int i = 0; i < matches.size(); i++) {
            MatchInfo match = matches.get(i);
            if (match.getStart() != allPositions.getStart(i) || match.getEnd() != allPositions.getEnd(i)) {
                throw new IllegalArgumentException("Stored match " + i + " does not match its position");
            }
        }
        return new MatchServiceResult(List.copyOf(matches), allPositions.size(), allPositions, null, -1, null, false);
    }

    /**
     * Creates an empty result for an empty or null pattern.
     *
     * @return an empty result with no matches and no error
     */
    public static MatchServiceResult empty() {
        return new MatchServiceResult(Collections.emptyList(), 0, MatchPositions.empty(), null, -1, null, false);
    }

    /**
     * Creates an error result for an invalid pattern.
     *
     * @param description the error description from Java
     * @param index the error position, or -1 if unknown
     * @return an error result
     */
    public static MatchServiceResult error(String description, int index) {
        if (description == null) {
            throw new IllegalArgumentException("Error description must not be null");
        }
        return new MatchServiceResult(
                Collections.emptyList(), 0, MatchPositions.empty(), description, index, null, false);
    }

    /**
     * Creates a result for a match that was stopped before it finished,
     * because it timed out or overflowed the regex engine's stack.
     * Any matches found before the stop are discarded.
     *
     * @param warning the user-facing warning text
     * @return a warning result with no matches
     * @throws IllegalArgumentException if warning is null
     */
    public static MatchServiceResult warning(String warning) {
        if (warning == null) {
            throw new IllegalArgumentException("Warning must not be null");
        }
        return new MatchServiceResult(Collections.emptyList(), 0, MatchPositions.empty(), null, -1, warning, false);
    }

    /**
     * Creates a result for a match the caller stopped through its cancel flag.
     * Any matches found before the stop are discarded.
     *
     * @return a cancelled result with no matches
     */
    public static MatchServiceResult cancelled() {
        return new MatchServiceResult(Collections.emptyList(), 0, MatchPositions.empty(), null, -1, null, true);
    }

    /**
     * Returns the maximum number of matches that will be stored.
     *
     * @return the match storage cap
     */
    public static int getMaxStoredMatches() {
        return MAX_STORED_MATCHES;
    }

    /**
     * Returns the stored matches (up to 10,000).
     *
     * @return an unmodifiable list of matches
     */
    public List<MatchInfo> getMatches() {
        return matches;
    }

    /**
     * Returns whether this result carries the position of every match.
     * Only a success built without positions, from a total count, lacks
     * them; empty, error, warning, and cancelled results have no
     * matches, so their positions are present but empty.
     *
     * @return true if getAllPositions() can be called
     */
    public boolean hasAllPositions() {
        return allPositions != null;
    }

    /**
     * Returns the position of every match, including those past the
     * stored-match cap, so the content view can highlight all of them
     * (WS-21). Ask MatchService to record them; they are not recorded
     * by default, to save memory when only counts are needed.
     *
     * @return the positions of all totalCount matches
     * @throws IllegalStateException if positions were not recorded
     */
    public MatchPositions getAllPositions() {
        if (allPositions == null) {
            throw new IllegalStateException("All match positions were not recorded for this result");
        }
        return allPositions;
    }

    /**
     * Returns the exact total number of matches found.
     *
     * @return the total match count
     */
    public long getTotalCount() {
        return totalCount;
    }

    /**
     * Returns whether this result represents a syntax error.
     *
     * @return true if the pattern was invalid
     */
    public boolean isError() {
        return errorDescription != null;
    }

    /**
     * Returns the error description, or null if no error.
     *
     * @return the error description
     */
    public String getErrorDescription() {
        return errorDescription;
    }

    /**
     * Returns the error position in the pattern, or -1 if unknown.
     *
     * @return the error index
     */
    public int getErrorIndex() {
        return errorIndex;
    }

    /**
     * Returns whether some matches were not stored due to the cap.
     *
     * @return true if totalCount exceeds the number of stored matches
     */
    public boolean isCapped() {
        return totalCount > matches.size();
    }

    /**
     * Returns whether the match was stopped before it finished.
     *
     * @return true if the match timed out or was too complex to run
     */
    public boolean hasWarning() {
        return warning != null;
    }

    /**
     * Returns the warning text, or null if the match ran to completion.
     *
     * @return the warning text
     */
    public String getWarning() {
        return warning;
    }

    /**
     * Returns whether the caller cancelled the match before it finished.
     * A cancelled result is not an error and not a warning; it only
     * means the matches are incomplete and should be ignored.
     *
     * @return true if the match was stopped by the cancel flag
     */
    public boolean isCancelled() {
        return cancelled;
    }

    /**
     * Returns whether the match ran to completion without an error,
     * a warning, or a cancel. Prefer this over checking {@link #isError()}
     * alone: warning and cancelled results have no error but also have
     * no usable matches.
     *
     * @return true if the matches and total count are complete
     */
    public boolean isSuccess() {
        return errorDescription == null && warning == null && !cancelled;
    }
}
