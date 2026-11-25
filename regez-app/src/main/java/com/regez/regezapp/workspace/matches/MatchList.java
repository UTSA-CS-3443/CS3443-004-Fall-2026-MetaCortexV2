/* *************************************************
 *  Purpose: The rows the Matches panel lists, with the
 *           true match total, which can be larger than
 *           the row count once the 10,000 cap is hit.
 ************************************************* */

package com.regez.regezapp.workspace.matches;

import java.util.List;

/**
 * Immutable list of rows plus the exact number of matches found (WS-33).
 */
public final class MatchList {

    private static final MatchList EMPTY = new MatchList(List.of(), 0);

    private final List<MatchRow> rows;
    private final long totalCount;

    /**
     * @param rows       the listed rows, in order; copied
     * @param totalCount every match found, listed or not
     * @throws IllegalArgumentException if rows is null or totalCount is
     *         smaller than the number of rows
     */
    public MatchList(List<MatchRow> rows, long totalCount) {
        if (rows == null) {
            throw new IllegalArgumentException("Rows must not be null");
        }
        if (totalCount < rows.size()) {
            throw new IllegalArgumentException("Total " + totalCount + " is smaller than the " + rows.size() + " rows");
        }
        this.rows = List.copyOf(rows);
        this.totalCount = totalCount;
    }

    /** @return a list with no rows and a total of 0 */
    public static MatchList empty() {
        return EMPTY;
    }

    /** @return the rows, unmodifiable */
    public List<MatchRow> getRows() {
        return rows;
    }

    /** @return the number of rows */
    public int size() {
        return rows.size();
    }

    /** @return every match found, including those past the cap */
    public long getTotalCount() {
        return totalCount;
    }

    /** @return true if some matches were counted but not listed */
    public boolean isCapped() {
        return totalCount > rows.size();
    }
}
