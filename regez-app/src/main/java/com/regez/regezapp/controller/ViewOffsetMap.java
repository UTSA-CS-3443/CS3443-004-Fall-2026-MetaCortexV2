/* *************************************************
 *  Purpose: Converts offsets in a file's text to
 *           offsets in the file view, which stores
 *           each \r\n line break as a single \n.
 ************************************************* */

package com.regez.regezapp.controller;

import java.util.Arrays;

/**
 * Folder mode matches run on a file's text as read, but the file view's
 * CodeArea replaces every \r\n, \r, and \n with one \n. A lone \r or \n
 * keeps its length; each \r\n loses one character, so every \r\n before
 * a match shifts it one character later in the view unless converted.
 */
public final class ViewOffsetMap {

    private static final String CRLF = "\r\n";

    private static final ViewOffsetMap NONE = new ViewOffsetMap(new int[0]);

    /** Sorted offsets of the \r of each \r\n in the original text. */
    private final int[] crlfStarts;

    private ViewOffsetMap(int[] crlfStarts) {
        this.crlfStarts = crlfStarts;
    }

    /**
     * @param text the text as read from the file
     * @return the map for that text
     * @throws IllegalArgumentException if text is null
     */
    public static ViewOffsetMap of(String text) {
        if (text == null) {
            throw new IllegalArgumentException("Text must not be null");
        }
        int[] starts = new int[16];
        int count = 0;
        int from = 0;
        int found;
        while ((found = text.indexOf(CRLF, from)) >= 0) {
            if (count == starts.length) {
                starts = Arrays.copyOf(starts, count * 2);
            }
            starts[count++] = found;
            from = found + CRLF.length();
        }
        return count == 0 ? NONE : new ViewOffsetMap(Arrays.copyOf(starts, count));
    }

    /** @return a map for text with no \r\n, which leaves offsets as they are */
    public static ViewOffsetMap none() {
        return NONE;
    }

    /**
     * Convert an offset in the original text to the view. An offset
     * between the \r and \n of a pair maps to the start of that break.
     *
     * @param offset an offset in the original text, 0 or more
     * @return the matching offset in the view
     */
    public int toView(int offset) {
        // Each \r\n starting before the offset is one character shorter in the view.
        int found = Arrays.binarySearch(crlfStarts, offset);
        int before = found >= 0 ? found : -found - 1;
        return offset - before;
    }
}
