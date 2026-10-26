package com.regez.core.grading;

/**
 * Purpose: Tracks the completion status of a single exercise.
 */
public enum ExerciseStatus {
    NOT_STARTED,
    IN_PROGRESS,
    SOLVED;

    /**
     * Returns the new status after a grading event.
     * Status only transitions on submit. Non-submit events (live
     * typing) always return the current status unchanged. Once
     * solved, the status stays solved regardless of later results.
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
        if (!isSubmit) {
            return current;
        }
        if (result.passed()) {
            return SOLVED;
        }
        return IN_PROGRESS;
    }
}
