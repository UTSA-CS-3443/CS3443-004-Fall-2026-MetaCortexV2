package com.regez.core.model.matching;

/**
 * Purpose: Represents a single match found by the MatchService,
 *          including its position and matched text.
 */
public class MatchInfo {

    private final int start;
    private final int end;
    private final String text;

    /**
     * Constructs a MatchInfo with the given range and matched text.
     *
     * @param start the start index of the match (inclusive)
     * @param end the end index of the match (exclusive)
     * @param text the matched text
     * @throws IllegalArgumentException if start is negative, end is less
     *         than start, or text is null
     */
    public MatchInfo(int start, int end, String text) {
        if (start < 0 || end < start) {
            throw new IllegalArgumentException("Invalid match range: " + start + ".." + end);
        }
        if (text == null) {
            throw new IllegalArgumentException("Match text must not be null");
        }
        this.start = start;
        this.end = end;
        this.text = text;
    }

    /**
     * Returns the start index of the match (inclusive).
     *
     * @return the start index
     */
    public int getStart() {
        return start;
    }

    /**
     * Returns the end index of the match (exclusive).
     *
     * @return the end index
     */
    public int getEnd() {
        return end;
    }

    /**
     * Returns the matched text.
     *
     * @return the matched text
     */
    public String getText() {
        return text;
    }

    /**
     * Returns whether this is a zero-length match.
     *
     * @return true if start equals end
     */
    public boolean isEmpty() {
        return start == end;
    }
}
