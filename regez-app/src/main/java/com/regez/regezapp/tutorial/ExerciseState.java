/* *************************************************
 *  Purpose: One exercise's pattern, latest grade, and
 *           status, with the rules for saving the
 *           pattern and for Submit (TUT-6, TUT-11,
 *           TUT-15).
 ************************************************* */

package com.regez.regezapp.tutorial;

import com.regez.core.content.Exercise;
import com.regez.core.grading.ExerciseStatus;
import com.regez.core.grading.GradeResult;
import com.regez.core.storage.ExerciseProgress;
import com.regez.core.storage.ProgressStore;
import java.io.UncheckedIOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.Objects;

/**
 * The state behind one exercise in the accordion. Holds no JavaFX
 * state, so the Submit rules can be tested without a window.
 *
 * <p>Typing never changes the status: only Submit does, through
 * {@link ExerciseStatus#derive}. The last pattern is saved each time it
 * is graded, and "Solved" stays when the pattern is edited afterwards.
 */
final class ExerciseState {
    private static final Logger LOG = System.getLogger(ExerciseState.class.getName());

    private final Exercise exercise;
    private final ProgressStore store;
    private ExerciseStatus status;
    private String pattern;
    private GradeResult result;

    /**
     * Loads an exercise's saved status and last pattern.
     *
     * @param exercise the exercise
     * @param store the store its progress is saved in
     * @throws NullPointerException if either argument is null
     */
    ExerciseState(Exercise exercise, ProgressStore store) {
        this.exercise = Objects.requireNonNull(exercise, "exercise");
        this.store = Objects.requireNonNull(store, "store");
        ExerciseProgress saved = store.get(exercise.id());
        status = saved.status();
        pattern = saved.lastPattern();
    }

    /** @return the exercise */
    Exercise exercise() {
        return exercise;
    }

    /** @return the saved status */
    ExerciseStatus status() {
        return status;
    }

    /** @return the pattern in the input */
    String pattern() {
        return pattern;
    }

    /** @return the grade of the current pattern, or null if it is not graded yet */
    GradeResult result() {
        return result;
    }

    /**
     * Records a pattern the learner typed. Its old grade no longer
     * applies, so the result is cleared until the new one arrives.
     *
     * @param newPattern the pattern now in the input
     * @throws NullPointerException if newPattern is null
     */
    void setPattern(String newPattern) {
        pattern = Objects.requireNonNull(newPattern, "newPattern");
        result = null;
    }

    /**
     * Records a grade and saves the pattern it was for, keeping the status.
     * A grade for an older pattern is ignored. A failed save is logged, not
     * thrown, since the learner can keep working and the next grade saves
     * again.
     *
     * @param gradedPattern the pattern that was graded
     * @param grade the grade
     * @return true if the grade was for the current pattern and was recorded
     * @throws NullPointerException if either argument is null
     */
    boolean recordResult(String gradedPattern, GradeResult grade) {
        if (!isCurrent(gradedPattern, grade)) {
            return false;
        }
        result = grade;
        try {
            store.save(exercise.id(), status, pattern);
        } catch (UncheckedIOException e) {
            LOG.log(Level.WARNING, "Could not save the pattern for exercise " + exercise.id(), e);
        }
        return true;
    }

    /**
     * Applies Submit with a grade of the current pattern: "Solved" when
     * every case passes, otherwise "In progress" (TUT-11). A grade for an
     * older pattern is ignored. The status changes only once it is saved.
     *
     * @param gradedPattern the pattern that was graded
     * @param grade the grade
     * @return true if the grade was for the current pattern and was applied
     * @throws NullPointerException if either argument is null
     * @throws UncheckedIOException if the new status cannot be saved; the
     *     status is then unchanged
     */
    boolean submit(String gradedPattern, GradeResult grade) {
        if (!isCurrent(gradedPattern, grade)) {
            return false;
        }
        result = grade;
        ExerciseStatus newStatus = ExerciseStatus.derive(status, true, grade);
        store.save(exercise.id(), newStatus, pattern);
        status = newStatus;
        return true;
    }

    /**
     * Checks that a grade belongs to the pattern now in the input.
     *
     * @param gradedPattern the pattern that was graded
     * @param grade the grade
     * @return true if gradedPattern is the current pattern
     */
    private boolean isCurrent(String gradedPattern, GradeResult grade) {
        Objects.requireNonNull(gradedPattern, "gradedPattern");
        Objects.requireNonNull(grade, "grade");
        return gradedPattern.equals(pattern);
    }
}
