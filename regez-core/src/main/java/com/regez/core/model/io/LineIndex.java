package com.regez.core.model.io;

import java.util.Arrays;

/**
 * Purpose: Maps character offsets in a text to line numbers.
 *          Treats \r\n, \n, and \r each as one line break,
 *          the rule every RegEz line number follows.
 */
public final class LineIndex {

    private final int[] lineStarts;

    /** Length of the indexed text. */
    private final int length;

    /** Whether the text ends with a line break. */
    private final boolean endsWithBreak;

    private LineIndex(int[] lineStarts, int length, boolean endsWithBreak) {
        this.lineStarts = lineStarts;
        this.length = length;
        this.endsWithBreak = endsWithBreak;
    }

    /**
     * Builds the index for a text. A line break at the very end of the
     * text does not start a new line in lineCount() or lineStarts(), the
     * rule FileReader has always used.
     *
     * @param text the text to index
     * @return the index
     * @throws IllegalArgumentException if text is null
     */
    public static LineIndex of(CharSequence text) {
        if (text == null) {
            throw new IllegalArgumentException("Text must not be null");
        }
        int[] starts = new int[16];
        int count = 1; // starts[0] is 0
        int length = text.length();
        for (int i = 0; i < length; i++) {
            char ch = text.charAt(i);
            if (ch != '\r' && ch != '\n') {
                continue;
            }
            if (ch == '\r' && i + 1 < length && text.charAt(i + 1) == '\n') {
                i++;
            }
            // A break at the very end starts no new line.
            if (i + 1 == length) {
                continue;
            }
            if (count == starts.length) {
                starts = Arrays.copyOf(starts, count * 2);
            }
            starts[count++] = i + 1;
        }
        char last = length > 0 ? text.charAt(length - 1) : 0;
        boolean endsWithBreak = last == '\n' || last == '\r';
        return new LineIndex(Arrays.copyOf(starts, count), length, endsWithBreak);
    }

    /**
     * Returns the number of lines; at least 1, even for empty text.
     *
     * @return the line count
     */
    public int lineCount() {
        return lineStarts.length;
    }

    /**
     * Returns a copy of the offsets where each line begins.
     *
     * @return the line-start offsets, starting with 0
     */
    public int[] lineStarts() {
        return Arrays.copyOf(lineStarts, lineStarts.length);
    }

    /**
     * Returns the 1-based line that contains an offset. An offset on a
     * line break belongs to the line the break ends. The end of a text
     * that ends with a line break is the one exception: the text views
     * show an empty line after that break, so the offset belongs to that
     * line, one past lineCount(). A zero-length match such as $ can sit
     * there. Any other offset past the end belongs to the last line.
     *
     * @param offset a character offset, 0 or more
     * @return the line number, starting at 1
     * @throws IllegalArgumentException if offset is negative
     */
    public int lineOf(int offset) {
        if (offset < 0) {
            throw new IllegalArgumentException("Offset must not be negative: " + offset);
        }
        if (endsWithBreak && offset >= length) {
            return lineStarts.length + 1;
        }
        int found = Arrays.binarySearch(lineStarts, offset);
        // Not found gives -(insertion point) - 1; the line is the one before that point.
        int index = found >= 0 ? found : -found - 2;
        return index + 1;
    }
}
