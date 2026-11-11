/* *************************************************
 *  Purpose: Tests WorkspaceController.formatSummary
 *           for comma-grouped counts and highlight-cap
 *           notification text.
 ************************************************* */

package com.regez.regezapp.workspace;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FormatSummaryTest {

    @Test
    void singleMatchSingularForm() {
        assertEquals("1 match", WorkspaceController.formatSummary(1, false));
    }

    @Test
    void smallCountNoCommas() {
        assertEquals("42 matches", WorkspaceController.formatSummary(42, false));
    }

    @Test
    void thousandsFormattedWithCommas() {
        assertEquals("1,624,126 matches", WorkspaceController.formatSummary(1_624_126, false));
    }

    @Test
    void zeroMatches() {
        assertEquals("0 matches", WorkspaceController.formatSummary(0, false));
    }

    @Test
    void cappedWithSingleMatchReturnsSingularForm() {
        assertEquals("1 match", WorkspaceController.formatSummary(1, true));
    }

    @Test
    void cappedShowsHighlightedCount() {
        assertEquals("10,000 of 50,000 matches highlighted", WorkspaceController.formatSummary(50_000, true));
    }

    @Test
    void cappedWithLargeCount() {
        assertEquals("10,000 of 1,624,126 matches highlighted", WorkspaceController.formatSummary(1_624_126, true));
    }
}
