/* *************************************************
 *  Purpose: Builds the Matches panel's header total
 *           ("7 total"), range indicator ("1-3 of 7"),
 *           and the notice shown past the 10,000 cap.
 ************************************************* */

package com.regez.regezapp.workspace.matches;

import com.regez.core.model.matching.MatchList;

/**
 * Text for the Matches panel (WS-30, WS-32, WS-33). The range counts
 * listed rows, so it ends at 10,000 once the cap is hit; the header total
 * and the cap notice give the true count.
 */
public final class MatchRangeFormatter {

    private MatchRangeFormatter() {}

    /**
     * @param totalCount every match found
     * @return e.g. "7 total" or "52,310 total"
     */
    public static String total(long totalCount) {
        return String.format("%,d total", totalCount);
    }

    /**
     * @param firstVisible index of the first visible row, from 0
     * @param lastVisible  index of the last visible row, from 0
     * @param rowCount     number of rows in the list
     * @return e.g. "1-3 of 7", "4 of 7" for a single row, or "" when there
     *         are no rows
     */
    public static String range(int firstVisible, int lastVisible, int rowCount) {
        if (rowCount <= 0) {
            return "";
        }
        int first = clamp(firstVisible, rowCount) + 1;
        int last = Math.max(first, clamp(lastVisible, rowCount) + 1);
        if (first == last) {
            return String.format("%,d of %,d", first, rowCount);
        }
        return String.format("%,d-%,d of %,d", first, last, rowCount);
    }

    /**
     * @param list the listed rows and total
     * @return the notice for a capped list, e.g. "Showing the first 10,000
     *         of 52,310 matches. The rest are counted but not listed.", or
     *         "" if every match is listed
     */
    public static String capNotice(MatchList list) {
        if (!list.isCapped()) {
            return "";
        }
        return String.format(
                "Showing the first %,d of %,d matches. The rest are counted but not listed.",
                list.size(), list.getTotalCount());
    }

    private static int clamp(int index, int rowCount) {
        return Math.max(0, Math.min(index, rowCount - 1));
    }
}
