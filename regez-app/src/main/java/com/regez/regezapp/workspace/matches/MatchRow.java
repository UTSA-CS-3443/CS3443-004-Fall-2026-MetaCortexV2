/* *************************************************
 *  Purpose: One row of the Matches panel: where the
 *           match is, and the text to show for it.
 ************************************************* */

package com.regez.regezapp.workspace.matches;

import java.nio.file.Path;

/**
 * A match as the Matches panel lists it (WS-30).
 *
 * @param file       path of the match's file relative to the chosen folder,
 *                   or null in Text mode
 * @param matchIndex index of the match within its file (Folder mode) or
 *                   within the text (Text mode), for selecting it
 * @param start      start offset of the match (inclusive)
 * @param end        end offset of the match (exclusive)
 * @param text       matched text for the row, one line and shortened
 * @param tooltip    longer matched text for the row's tooltip
 * @param location   "Line 2" in Text mode, "src/utils.js : 2" in Folder mode
 */
public record MatchRow(Path file, int matchIndex, int start, int end, String text, String tooltip, String location) {

    /**
     * @throws IllegalArgumentException if text, tooltip, or location is
     *         null, or the index or offsets are invalid
     */
    public MatchRow {
        if (text == null || tooltip == null || location == null) {
            throw new IllegalArgumentException("Text, tooltip, and location must not be null");
        }
        if (matchIndex < 0 || start < 0 || end < start) {
            throw new IllegalArgumentException(
                    "Invalid match index or offsets: " + matchIndex + ", " + start + "-" + end);
        }
    }

    /** @return true if the match has zero length */
    public boolean isEmpty() {
        return start == end;
    }
}
