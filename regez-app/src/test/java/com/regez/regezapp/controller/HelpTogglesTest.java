/* *************************************************
 *  Purpose: Tests HelpToggles, the open or closed
 *           state of an exercise's hint and solution
 *           panels (TUT-9, TUT-10).
 ************************************************* */

package com.regez.regezapp.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.regezapp.controller.HelpToggles.Panel;
import java.util.List;
import org.junit.jupiter.api.Test;

class HelpTogglesTest {

    private final HelpToggles toggles = new HelpToggles(true);

    @Test
    void exerciseWithAHintHasBothPanelsHintFirst() {
        assertEquals(List.of(Panel.HINT, Panel.SOLUTION), toggles.panels());
    }

    @Test
    void exerciseWithoutAHintHasOnlyTheSolution() {
        assertEquals(List.of(Panel.SOLUTION), new HelpToggles(false).panels());
    }

    @Test
    void panelsStartClosedWithShowLabels() {
        assertFalse(toggles.isOpen(Panel.HINT));
        assertFalse(toggles.isOpen(Panel.SOLUTION));
        assertEquals("Hint", toggles.label(Panel.HINT));
        assertEquals("Show solution", toggles.label(Panel.SOLUTION));
    }

    @Test
    void hintAndSolutionCanBeOpenTogether() {
        toggles.toggle(Panel.HINT);
        toggles.toggle(Panel.SOLUTION);

        assertTrue(toggles.isOpen(Panel.HINT));
        assertTrue(toggles.isOpen(Panel.SOLUTION));
        assertEquals("Hide hint", toggles.label(Panel.HINT));
        assertEquals("Hide solution", toggles.label(Panel.SOLUTION));
    }

    @Test
    void openingOnePanelLeavesTheOtherAlone() {
        toggles.toggle(Panel.SOLUTION);

        assertTrue(toggles.isOpen(Panel.SOLUTION));
        assertFalse(toggles.isOpen(Panel.HINT));
    }

    @Test
    void togglingTwiceClosesAndRestoresTheLabel() {
        toggles.toggle(Panel.HINT);
        toggles.toggle(Panel.HINT);

        assertFalse(toggles.isOpen(Panel.HINT));
        assertEquals("Hint", toggles.label(Panel.HINT));
    }

    @Test
    void togglingAMissingHintIsRejected() {
        HelpToggles noHint = new HelpToggles(false);

        assertThrows(IllegalArgumentException.class, () -> noHint.toggle(Panel.HINT));
        assertThrows(NullPointerException.class, () -> noHint.toggle(null));
    }
}
