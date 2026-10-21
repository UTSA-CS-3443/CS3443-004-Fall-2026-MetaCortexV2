package com.regez.core.matching;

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
    private final String errorDescription;
    private final int errorIndex;

    private MatchServiceResult(List<MatchInfo> matches, long totalCount, String errorDescription, int errorIndex) {
        this.matches = matches;
        this.totalCount = totalCount;
        this.errorDescription = errorDescription;
        this.errorIndex = errorIndex;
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
        return new MatchServiceResult(List.copyOf(matches), totalCount, null, -1);
    }

    /**
     * Creates an empty result for an empty or null pattern.
     *
     * @return an empty result with no matches and no error
     */
    public static MatchServiceResult empty() {
        return new MatchServiceResult(Collections.emptyList(), 0, null, -1);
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
        return new MatchServiceResult(Collections.emptyList(), 0, description, index);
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
}
