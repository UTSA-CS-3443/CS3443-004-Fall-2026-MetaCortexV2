/* *************************************************
 *  Purpose: Tests when a key press clears the
 *           Reference screen's search (REF-3).
 ************************************************* */

package com.regez.regezapp.controller;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.scene.input.KeyCode;
import org.junit.jupiter.api.Test;

class ClearSearchOnEscapeTest {

    /** Esc with text in the search box clears it. */
    @Test
    void escapeWithTextClearsSearch() {
        assertTrue(ReferenceController.shouldClearSearch(KeyCode.ESCAPE, "anchor"));
    }

    /** Esc on an empty search is left alone, so other handlers still receive it. */
    @Test
    void escapeWithEmptySearchIsNotHandled() {
        assertFalse(ReferenceController.shouldClearSearch(KeyCode.ESCAPE, ""));
    }

    /** Keys other than Esc never clear the search. */
    @Test
    void otherKeyDoesNotClearSearch() {
        assertFalse(ReferenceController.shouldClearSearch(KeyCode.ENTER, "anchor"));
    }

    /** A null search text is treated as empty instead of throwing. */
    @Test
    void escapeWithNullSearchIsNotHandled() {
        assertFalse(ReferenceController.shouldClearSearch(KeyCode.ESCAPE, null));
    }
}
