/* *************************************************
 *  Purpose: Reads and resets a lesson's saved
 *           exercise progress, so the Tutorial
 *           screen can show lesson statuses and
 *           solved counts (TUT-2, TUT-3, TUT-15).
 ************************************************* */
package com.regez.core.tutorial;

import com.regez.core.content.Exercise;
import com.regez.core.content.Lesson;
import com.regez.core.grading.ExerciseStatus;
import com.regez.core.grading.LessonStatus;
import com.regez.core.storage.ProgressStore;
import java.util.List;
import java.util.Objects;

/**
 * Lesson-level view of the per-exercise progress in a {@link ProgressStore}.
 */
public final class LessonProgress {

    private static final String NO_PATTERN = "";

    private final ProgressStore store;

    /**
     * Creates a view over the given store.
     *
     * @param store the store holding each exercise's progress
     * @throws NullPointerException if store is null
     */
    public LessonProgress(ProgressStore store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    /**
     * Derives a lesson's status from its exercises' saved statuses.
     *
     * @param lesson the lesson
     * @return DONE when every exercise is solved, IN_PROGRESS when any
     *     exercise was submitted but not all are solved, else NOT_STARTED
     * @throws NullPointerException if lesson is null
     */
    public LessonStatus statusOf(Lesson lesson) {
        return LessonStatus.derive(exerciseStatuses(lesson));
    }

    /**
     * Counts a lesson's solved exercises.
     *
     * @param lesson the lesson
     * @return the number of exercises whose saved status is SOLVED
     * @throws NullPointerException if lesson is null
     */
    public int solvedCount(Lesson lesson) {
        return (int) exerciseStatuses(lesson).stream()
                .filter(status -> status == ExerciseStatus.SOLVED)
                .count();
    }

    /**
     * Clears every exercise in a lesson back to "Not started" with no
     * pattern. Other lessons are untouched.
     *
     * <p>Each exercise is saved separately, so if a write fails partway the
     * exercises before it are already cleared and the rest are not.
     *
     * @param lesson the lesson to reset
     * @throws NullPointerException if lesson is null
     * @throws java.io.UncheckedIOException if the store cannot be written
     */
    public void reset(Lesson lesson) {
        for (Exercise exercise : Objects.requireNonNull(lesson, "lesson").exercises()) {
            store.save(exercise.id(), ExerciseStatus.NOT_STARTED, NO_PATTERN);
        }
    }

    /**
     * Reads each exercise's saved status in lesson order.
     *
     * @param lesson the lesson
     * @return the statuses, one per exercise
     */
    private List<ExerciseStatus> exerciseStatuses(Lesson lesson) {
        return Objects.requireNonNull(lesson, "lesson").exercises().stream()
                .map(exercise -> store.get(exercise.id()).status())
                .toList();
    }
}
