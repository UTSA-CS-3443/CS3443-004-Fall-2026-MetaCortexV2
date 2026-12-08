package com.regez.core.model.matching;

import java.util.List;

/**
 * Purpose: Holds the start and end offset of every match in one
 *          text, with no matched text, so all matches can be
 *          highlighted (WS-21) even past the 10,000-match list
 *          cap (WS-33). Two ints per match keeps even the worst
 *          case, a zero-length match at every offset of a 2 MB
 *          text, to about 16 MB.
 *
 * <p>Positions are in Matcher.find() order: each match starts at or
 * after the end of the one before it. Starts and ends are therefore
 * both sorted, so callers can binary search either one.
 */
public final class MatchPositions {

    private static final MatchPositions EMPTY = new MatchPositions(new int[0], new int[0]);

    private final int[] starts;
    private final int[] ends;

    /**
     * Wraps arrays that MatchService filled in find() order. The arrays
     * are kept, not copied, and must not be changed afterwards.
     *
     * @param starts start offset of each match, inclusive
     * @param ends end offset of each match, exclusive; same length as starts
     */
    MatchPositions(int[] starts, int[] ends) {
        this.starts = starts;
        this.ends = ends;
    }

    /**
     * Returns positions holding no matches.
     *
     * @return the shared empty instance
     */
    public static MatchPositions empty() {
        return EMPTY;
    }

    /**
     * Copies the positions out of a list of matches.
     *
     * @param matches matches in Matcher.find() order
     * @return positions with one entry per match, in the same order
     * @throws IllegalArgumentException if matches is null, contains null,
     *         or a match starts before the previous match ends
     */
    public static MatchPositions of(List<MatchInfo> matches) {
        if (matches == null) {
            throw new IllegalArgumentException("Matches must not be null");
        }
        int[] starts = new int[matches.size()];
        int[] ends = new int[matches.size()];
        for (int i = 0; i < starts.length; i++) {
            MatchInfo match = matches.get(i);
            if (match == null) {
                throw new IllegalArgumentException("Match " + i + " must not be null");
            }
            if (i > 0 && match.getStart() < ends[i - 1]) {
                throw new IllegalArgumentException("Match " + i + " starts before the previous match ends");
            }
            starts[i] = match.getStart();
            ends[i] = match.getEnd();
        }
        return new MatchPositions(starts, ends);
    }

    /**
     * Returns the number of matches.
     *
     * @return the match count
     */
    public int size() {
        return starts.length;
    }

    /**
     * Returns the start offset of a match (inclusive).
     *
     * @param index the match index, from 0 to size() - 1
     * @return the start offset
     * @throws IndexOutOfBoundsException if index is out of range
     */
    public int getStart(int index) {
        return starts[index];
    }

    /**
     * Returns the end offset of a match (exclusive).
     *
     * @param index the match index, from 0 to size() - 1
     * @return the end offset
     * @throws IndexOutOfBoundsException if index is out of range
     */
    public int getEnd(int index) {
        return ends[index];
    }

    /**
     * Returns whether a match is zero-length.
     *
     * @param index the match index, from 0 to size() - 1
     * @return true if the match starts and ends at the same offset
     * @throws IndexOutOfBoundsException if index is out of range
     */
    public boolean isEmpty(int index) {
        return starts[index] == ends[index];
    }
}
