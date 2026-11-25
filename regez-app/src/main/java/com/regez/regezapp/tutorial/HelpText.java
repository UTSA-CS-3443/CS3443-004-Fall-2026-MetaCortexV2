/* *************************************************
 *  Purpose: Labels for an exercise's hint and
 *           solution toggles, which name what pressing
 *           them will do (TUT-9, TUT-10).
 ************************************************* */

package com.regez.regezapp.tutorial;

/** Words for the hint and solution buttons and panels. */
final class HelpText {

    /** Heading over the solution panel. */
    static final String SOLUTION_HEADING = "SOLUTION";

    /** Copies the solution into the pattern input. */
    static final String USE_SOLUTION_LABEL = "Use solution";

    private static final String SHOW_HINT_LABEL = "Hint";
    private static final String HIDE_HINT_LABEL = "Hide hint";
    private static final String SHOW_SOLUTION_LABEL = "Show solution";
    private static final String HIDE_SOLUTION_LABEL = "Hide solution";

    private HelpText() {}

    /**
     * Labels the hint button (TUT-9).
     *
     * @param isHintShown true if the hint panel is open
     * @return "Hide hint" while the hint is shown, otherwise "Hint"
     */
    static String hintButtonLabel(boolean isHintShown) {
        return isHintShown ? HIDE_HINT_LABEL : SHOW_HINT_LABEL;
    }

    /**
     * Labels the solution button (TUT-10).
     *
     * @param isSolutionShown true if the solution panel is open
     * @return "Hide solution" while the solution is shown, otherwise "Show solution"
     */
    static String solutionButtonLabel(boolean isSolutionShown) {
        return isSolutionShown ? HIDE_SOLUTION_LABEL : SHOW_SOLUTION_LABEL;
    }
}
