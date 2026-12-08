/* *************************************************
 *  Purpose: Tests WorkspaceController.formatSummary
 *           for comma-grouped match counts.
 ************************************************* */

package com.regez.regezapp.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FormatSummaryTest {

    @Test
    void singleMatchSingularForm() {
        assertEquals("1 match", WorkspaceController.formatSummary(1));
    }

    @Test
    void smallCountNoCommas() {
        assertEquals("42 matches", WorkspaceController.formatSummary(42));
    }

    @Test
    void thousandsFormattedWithCommas() {
        assertEquals("1,624,126 matches", WorkspaceController.formatSummary(1_624_126));
    }

    @Test
    void zeroMatches() {
        assertEquals("0 matches", WorkspaceController.formatSummary(0));
    }
}
