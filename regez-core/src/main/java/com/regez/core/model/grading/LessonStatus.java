package com.regez.core.model.grading;

import java.util.List;

/**
 * Purpose: Derives the completion status of a lesson from its
 *          exercises.
 */
public enum LessonStatus {
    NOT_STARTED,
    IN_PROGRESS,
    DONE;

    /**
     * Derives the lesson status from its exercise statuses.
     * Done when all are solved. In progress when at least one
     * is not NOT_STARTED and not all are solved. Not started
     * when all are NOT_STARTED or the list is empty.
     *
     * @param statuses the exercise statuses for this lesson
     * @return the derived lesson status
     */
    public static LessonStatus derive(List<ExerciseStatus> statuses) {
        if (statuses.isEmpty()) {
            return NOT_STARTED;
        }
        boolean allSolved = statuses.stream().allMatch(s -> s == ExerciseStatus.SOLVED);
        if (allSolved) {
            return DONE;
        }
        boolean anyStarted = statuses.stream().anyMatch(s -> s != ExerciseStatus.NOT_STARTED);
        if (anyStarted) {
            return IN_PROGRESS;
        }
        return NOT_STARTED;
    }
}
