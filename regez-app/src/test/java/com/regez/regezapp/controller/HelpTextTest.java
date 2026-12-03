/* *************************************************
 *  Purpose: Tests HelpText, the labels of an
 *           exercise's hint and solution toggles
 *           (TUT-9, TUT-10).
 ************************************************* */

package com.regez.regezapp.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HelpTextTest {

    @Test
    void hintButtonSwitchesToHideHintWhileOpen() {
        assertEquals("Hint", HelpText.hintButtonLabel(false));
        assertEquals("Hide hint", HelpText.hintButtonLabel(true));
    }

    @Test
    void solutionButtonSwitchesToHideSolutionWhileOpen() {
        assertEquals("Show solution", HelpText.solutionButtonLabel(false));
        assertEquals("Hide solution", HelpText.solutionButtonLabel(true));
    }
}
