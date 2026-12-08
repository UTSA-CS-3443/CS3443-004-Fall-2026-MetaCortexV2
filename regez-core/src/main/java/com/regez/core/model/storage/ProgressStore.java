package com.regez.core.model.storage;

import com.regez.core.model.grading.ExerciseStatus;

/**
 * Defines operations for remembering tutorial exercise progress between
 * application sessions.
 */
public interface ProgressStore {

    /**
     * Retrieves the saved progress for an exercise.
     *
     * @param exerciseId the exercise identifier
     * @return the saved progress, or "Not started" with an empty pattern
     *         if the exercise has never been touched
     * @throws IllegalArgumentException if exerciseId is null or blank
     */
    ExerciseProgress get(String exerciseId);

    /**
     * Saves progress for an exercise, replacing any earlier entry.
     *
     * @param exerciseId the exercise identifier
     * @param status the new status
     * @param lastPattern the last pattern the learner entered
     * @throws IllegalArgumentException if any argument is null, or exerciseId is blank
     */
    void save(String exerciseId, ExerciseStatus status, String lastPattern);
}
