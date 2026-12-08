package com.regez.core.model.storage;

import com.regez.core.model.grading.ExerciseStatus;

/**
 * Purpose: One exercise's saved progress: its status and the last
 *          pattern the learner typed (empty if none yet).
 *
 * @param status the exercise status
 * @param lastPattern the last pattern entered, never null
 */
public record ExerciseProgress(ExerciseStatus status, String lastPattern) {

    public ExerciseProgress {
        if (status == null) {
            throw new IllegalArgumentException("Status must not be null");
        }
        if (lastPattern == null) {
            throw new IllegalArgumentException("Last pattern must not be null");
        }
    }
}
