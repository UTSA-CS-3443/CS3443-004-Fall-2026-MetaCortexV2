/* *************************************************
 *  Purpose: Tests the Reference screen's empty-state
 *           text shown when a search matches no
 *           tokens (REF-3).
 ************************************************* */

package com.regez.regezapp.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class NoMatchesMessageTest {

    /** The message quotes the query the user typed. */
    @Test
    void messageQuotesQuery() {
        assertEquals("No tokens match “xyzzy”", ReferenceController.noMatchesMessage("xyzzy"));
    }

    /** Spaces around the query are dropped so the quotes hug the text. */
    @Test
    void messageStripsSurroundingSpaces() {
        assertEquals("No tokens match “abc”", ReferenceController.noMatchesMessage("  abc "));
    }

    /** Characters with regex meaning are shown as typed. */
    @Test
    void messageKeepsSpecialCharacters() {
        assertEquals("No tokens match “(?<x>”", ReferenceController.noMatchesMessage("(?<x>"));
    }
}
