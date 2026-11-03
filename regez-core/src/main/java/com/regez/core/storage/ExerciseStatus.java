package com.regez.core.storage;

/**
 * Purpose: The three states an exercise can be in, with the label
 *          the tutorial screen shows for each.
 */
public enum ExerciseStatus {
    NOT_STARTED("Not started"),
    IN_PROGRESS("In progress"),
    SOLVED("Solved");

    private final String label;

    ExerciseStatus(String label) {
        this.label = label;
    }

    /** @return the user-facing label for this status */
    public String getLabel() {
        return label;
    }
}
