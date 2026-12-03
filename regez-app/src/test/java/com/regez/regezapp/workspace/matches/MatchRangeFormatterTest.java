/* *************************************************
 *  Purpose: Tests the Matches panel's total, range
 *           indicator, and cap notice text, and the
 *           MatchList and MatchRow checks.
 ************************************************* */

package com.regez.regezapp.workspace.matches;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.regez.core.model.matching.MatchList;
import com.regez.core.model.matching.MatchRow;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MatchRangeFormatterTest {

    private static List<MatchRow> rows(int count) {
        List<MatchRow> rows = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            rows.add(new MatchRow(null, i, i, i + 1, "a", "a", "Line 1"));
        }
        return rows;
    }

    @Test
    void totalMatchesTheSpecExample() {
        assertEquals("7 total", MatchRangeFormatter.total(7));
        assertEquals("52,310 total", MatchRangeFormatter.total(52_310));
    }

    @Test
    void rangeMatchesTheSpecExample() {
        assertEquals("1-3 of 7", MatchRangeFormatter.range(0, 2, 7));
    }

    @Test
    void rangeCountsRowsWithGrouping() {
        assertEquals("9,989-10,000 of 10,000", MatchRangeFormatter.range(9_988, 9_999, 10_000));
    }

    @Test
    void singleVisibleRowShowsOneNumber() {
        assertEquals("1 of 1", MatchRangeFormatter.range(0, 0, 1));
    }

    @Test
    void rangeIsClampedToTheRows() {
        assertEquals("1-7 of 7", MatchRangeFormatter.range(-1, 20, 7));
    }

    @Test
    void noRowsGivesEmptyRange() {
        assertEquals("", MatchRangeFormatter.range(0, 0, 0));
    }

    @Test
    void capNoticeMatchesThePlan() {
        MatchList capped = new MatchList(rows(3), 52_310);
        assertEquals(
                "Showing the first 3 of 52,310 matches. The rest are counted but not listed.",
                MatchRangeFormatter.capNotice(capped));
    }

    @Test
    void noCapNoticeWhenEveryMatchIsListed() {
        assertEquals("", MatchRangeFormatter.capNotice(new MatchList(rows(3), 3)));
    }

    @Test
    void matchListRejectsTotalBelowRowCount() {
        assertThrows(IllegalArgumentException.class, () -> new MatchList(rows(3), 2));
    }

    @Test
    void matchRowRejectsBadOffsets() {
        assertThrows(IllegalArgumentException.class, () -> new MatchRow(null, 0, 5, 4, "a", "a", "Line 1"));
        assertThrows(IllegalArgumentException.class, () -> new MatchRow(null, -1, 0, 1, "a", "a", "Line 1"));
    }
}
