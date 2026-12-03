/* *************************************************
 *  Purpose: Words for an exercise's hint and
 *           solution buttons and panels; the toggles
 *           name what pressing them will do (TUT-9,
 *           TUT-10).
 ************************************************* */

package com.regez.regezapp.controller;

/** Words for the hint and solution buttons and panels. */
public final class HelpText {

    /** Heading over the solution panel. */
    public static final String SOLUTION_HEADING = "SOLUTION";

    /** Label of the button that copies the solution into the pattern input. */
    public static final String USE_SOLUTION_LABEL = "Use solution";

    private static final String SHOW_HINT_LABEL = "Hint";
    private static final String HIDE_HINT_LABEL = "Hide hint";
    private static final String SHOW_SOLUTION_LABEL = "Show solution";
    private static final String HIDE_SOLUTION_LABEL = "Hide solution";

    private HelpText() {}

    /**
     * Labels the hint button (TUT-9).
     *
     * @param isOpen true if the hint panel is open
     * @return the hide label while the hint is open, otherwise the show label
     */
    static String hintButtonLabel(boolean isOpen) {
        return isOpen ? HIDE_HINT_LABEL : SHOW_HINT_LABEL;
    }

    /**
     * Labels the solution button (TUT-10).
     *
     * @param isOpen true if the solution panel is open
     * @return the hide label while the solution is open, otherwise the show label
     */
    static String solutionButtonLabel(boolean isOpen) {
        return isOpen ? HIDE_SOLUTION_LABEL : SHOW_SOLUTION_LABEL;
    }
}
