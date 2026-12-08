package com.regez.core.model.grading;

/**
 * Purpose: The three states an exercise can be in, with the label
 *          the tutorial screen shows for each and the rule for
 *          moving between them when an exercise is graded.
 */
public enum ExerciseStatus {
    NOT_STARTED("Not started"),
    IN_PROGRESS("In progress"),
    SOLVED("Solved");

    private final String label;

    /**
     * Creates a status with its user-facing label.
     *
     * @param label the text the tutorial screen shows for this status
     */
    ExerciseStatus(String label) {
        this.label = label;
    }

    /** @return the user-facing label for this status */
    public String getLabel() {
        return label;
    }

    /**
     * Returns the new status after a grading event.
     * Status only transitions on submit. Non-submit events (live
     * typing) always return the current status unchanged, and so
     * does a submit that was never really attempted: one that was
     * cancelled or had no pattern. Once solved, the status stays
     * solved regardless of later results.
     *
     * @param current the current exercise status
     * @param isSubmit true if the user pressed Submit
     * @param result the grading result
     * @return the new status
     */
    public static ExerciseStatus derive(ExerciseStatus current, boolean isSubmit, GradeResult result) {
        if (current == SOLVED) {
            return SOLVED;
        }
        if (!isSubmit || !result.wasAttempted()) {
            return current;
        }
        if (result.passed()) {
            return SOLVED;
        }
        return IN_PROGRESS;
    }
}
