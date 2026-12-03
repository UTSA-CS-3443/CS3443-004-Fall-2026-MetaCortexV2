package com.regez.core.model.storage;

import com.regez.core.model.grading.ExerciseStatus;
import java.util.HashMap;
import java.util.Map;

/**
 * Purpose: Exercise progress held only in memory. Used when the
 *          progress file cannot be opened, so the Tutorial still
 *          works for the session but nothing is saved.
 */
public class InMemoryProgressStore implements ProgressStore {

    private static final String NO_PATTERN = "";

    private final Map<String, ExerciseProgress> progressById = new HashMap<>();

    @Override
    public synchronized ExerciseProgress get(String exerciseId) {
        requireId(exerciseId);
        return progressById.getOrDefault(exerciseId, new ExerciseProgress(ExerciseStatus.NOT_STARTED, NO_PATTERN));
    }

    @Override
    public synchronized void save(String exerciseId, ExerciseStatus status, String lastPattern) {
        requireId(exerciseId);
        if (status == null || lastPattern == null) {
            throw new IllegalArgumentException("Status and last pattern must not be null");
        }
        progressById.put(exerciseId, new ExerciseProgress(status, lastPattern));
    }

    /**
     * Checks an exercise id against the ProgressStore contract.
     *
     * @param exerciseId the id to check
     * @throws IllegalArgumentException if the id is null or blank
     */
    private static void requireId(String exerciseId) {
        if (exerciseId == null || exerciseId.isBlank()) {
            throw new IllegalArgumentException("Exercise id must not be blank");
        }
    }
}
