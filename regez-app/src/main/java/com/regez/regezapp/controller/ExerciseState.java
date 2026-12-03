/* *************************************************
 *  Purpose: One exercise's pattern, latest grade, and
 *           status, with the rules for saving the
 *           pattern and for Submit (TUT-6, TUT-11,
 *           TUT-15).
 ************************************************* */

package com.regez.regezapp.controller;

import com.regez.core.model.content.Exercise;
import com.regez.core.model.grading.ExerciseStatus;
import com.regez.core.model.grading.GradeResult;
import com.regez.core.model.storage.ExerciseProgress;
import com.regez.core.model.storage.ProgressStore;
import com.regez.regezapp.controller.ExerciseGrader.GradingHandle;
import java.io.UncheckedIOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.Objects;

/**
 * The state behind one exercise in the accordion. Holds no JavaFX
 * state, so the Submit rules can be tested without a window.
 *
 * <p>Typing never changes the status: only Submit does, through
 * {@link ExerciseStatus#derive}. The last pattern is saved when a grade
 * for it arrives, and also by {@link #savePattern} when the learner leaves
 * the lesson before that grade arrives; either way only if it differs from
 * the saved one. "Solved" stays when the pattern is edited afterwards.
 *
 * <p>The running Submit is held here rather than on a pane, so every pane
 * showing this exercise sees it, and an edit from any of them cancels it.
 */
public final class ExerciseState {
    private static final Logger LOG = System.getLogger(ExerciseState.class.getName());

    private final Exercise exercise;
    private final ProgressStore store;
    private ExerciseStatus status;
    private String pattern;
    private String savedPattern;
    private GradeResult result;
    private boolean isSaveFailing;
    private boolean isSubmitSaveFailing;
    private boolean isSubmitGradingFailing;
    private GradingHandle runningSubmit = GradingHandle.NONE;

    /**
     * Loads an exercise's saved status and last pattern.
     *
     * @param exercise the exercise
     * @param store the store its progress is saved in
     * @throws NullPointerException if either argument is null
     */
    public ExerciseState(Exercise exercise, ProgressStore store) {
        this.exercise = Objects.requireNonNull(exercise, "exercise");
        this.store = Objects.requireNonNull(store, "store");
        ExerciseProgress saved = store.get(exercise.id());
        status = saved.status();
        pattern = saved.lastPattern();
        savedPattern = pattern;
    }

    /** @return the exercise */
    public Exercise exercise() {
        return exercise;
    }

    /** @return the saved status */
    public ExerciseStatus status() {
        return status;
    }

    /** @return the pattern in the input */
    public String pattern() {
        return pattern;
    }

    /**
     * Returns the latest grade. While a newly typed pattern is being graded
     * this is still the previous pattern's grade, so the screen does not
     * blank out between keystrokes; Submit never uses it.
     *
     * @return the latest grade, or null if nothing was graded yet
     */
    public GradeResult result() {
        return result;
    }

    /** @return true if the last attempt to save the pattern failed and nothing has saved it since */
    public boolean isSaveFailing() {
        return isSaveFailing;
    }

    /**
     * Returns whether the last Submit could not be saved. Kept here rather
     * than on a pane, so a pane shown after the learner came back to the
     * lesson also reports a Submit that failed after they left.
     *
     * @return true if the last Submit's save failed and the learner has
     *     not edited the pattern or submitted again since
     */
    public boolean isSubmitSaveFailing() {
        return isSubmitSaveFailing;
    }

    /**
     * Returns whether the last Submit could not be graded. Kept here for
     * the same reason as {@link #isSubmitSaveFailing}.
     *
     * @return true if grading the last Submit failed and the learner has
     *     not edited the pattern or submitted again since
     */
    public boolean isSubmitGradingFailing() {
        return isSubmitGradingFailing;
    }

    /** @return true if a Submit grade is running */
    public boolean isSubmitting() {
        return runningSubmit != GradingHandle.NONE;
    }

    /**
     * Records a pattern the learner typed. The latest grade is kept until
     * the new pattern's grade arrives. A running Submit is cancelled and a
     * failed one is no longer reported, since its pattern is gone; this
     * holds even if the learner later types that pattern again.
     *
     * @param newPattern the pattern now in the input
     * @throws NullPointerException if newPattern is null
     */
    public void setPattern(String newPattern) {
        pattern = Objects.requireNonNull(newPattern, "newPattern");
        cancelSubmit();
        isSubmitSaveFailing = false;
        isSubmitGradingFailing = false;
    }

    /**
     * Records the grade a Submit is waiting for, cancelling any Submit
     * still running. Its result must arrive later, through
     * {@link #submit} or {@link #failSubmit}, not before this is called.
     *
     * @param handle cancels the Submit's grade
     * @throws NullPointerException if handle is null
     */
    public void startSubmit(GradingHandle handle) {
        Objects.requireNonNull(handle, "handle");
        runningSubmit.cancel();
        runningSubmit = handle;
        isSubmitGradingFailing = false;
    }

    /**
     * Cancels the running Submit, if any, so its result is dropped, for
     * example before the lesson is reset.
     */
    public void cancelSubmit() {
        runningSubmit.cancel();
        runningSubmit = GradingHandle.NONE;
    }

    /**
     * Ends the running Submit because its grading failed, and forgets the
     * latest grade, which would describe a different pattern. The failure
     * is reported by {@link #isSubmitGradingFailing}.
     */
    public void failSubmit() {
        runningSubmit = GradingHandle.NONE;
        result = null;
        isSubmitGradingFailing = true;
    }

    /**
     * Forgets the latest grade, for when grading failed and the old grade
     * would describe a different pattern.
     */
    public void clearResult() {
        result = null;
    }

    /**
     * Records a grade and saves its pattern as {@link #savePattern} does.
     * A grade for an older pattern is ignored.
     *
     * @param gradedPattern the pattern that was graded
     * @param grade the grade
     * @return true if the grade was for the current pattern and was recorded
     * @throws NullPointerException if either argument is null
     */
    public boolean recordResult(String gradedPattern, GradeResult grade) {
        if (!isCurrent(gradedPattern, grade)) {
            return false;
        }
        result = grade;
        savePattern();
        return true;
    }

    /**
     * Saves the current pattern with the current status if it differs from
     * the saved one. A pattern equal to the saved one needs no write, which
     * also clears an earlier save failure. A failed save is logged and
     * reported by {@link #isSaveFailing} rather than thrown, since the
     * learner can keep working and the next save tries again.
     */
    public void savePattern() {
        if (pattern.equals(savedPattern)) {
            isSaveFailing = false;
            return;
        }
        try {
            store.save(exercise.id(), status, pattern);
            savedPattern = pattern;
            isSaveFailing = false;
        } catch (UncheckedIOException e) {
            LOG.log(Level.WARNING, "Could not save the pattern for exercise " + exercise.id(), e);
            isSaveFailing = true;
        }
    }

    /**
     * Ends the running Submit and applies it with a grade of the current
     * pattern, through
     * {@link ExerciseStatus#derive} (TUT-11): "Solved" when every case
     * passes, "In progress" when an attempted pattern fails, and unchanged
     * for an empty pattern or an exercise already solved. A grade for an
     * older pattern is ignored. The status changes only once it is saved;
     * a failed save is logged, leaves the status unchanged, and is reported
     * by {@link #isSubmitSaveFailing} rather than thrown.
     *
     * @param gradedPattern the pattern that was graded
     * @param grade the grade
     * @return true if the grade was for the current pattern, so Submit was
     *     attempted
     * @throws NullPointerException if either argument is null
     */
    public boolean submit(String gradedPattern, GradeResult grade) {
        boolean isForCurrentPattern = isCurrent(gradedPattern, grade);
        runningSubmit = GradingHandle.NONE;
        if (!isForCurrentPattern) {
            return false;
        }
        ExerciseStatus newStatus = ExerciseStatus.derive(status, true, grade);
        try {
            store.save(exercise.id(), newStatus, pattern);
        } catch (UncheckedIOException e) {
            LOG.log(Level.WARNING, "Could not save Submit for exercise " + exercise.id(), e);
            isSubmitSaveFailing = true;
            return true;
        }
        isSubmitSaveFailing = false;
        result = grade;
        status = newStatus;
        savedPattern = pattern;
        isSaveFailing = false;
        return true;
    }

    /**
     * Checks that a grade belongs to the pattern now in the input.
     *
     * @param gradedPattern the pattern that was graded
     * @param grade the grade
     * @return true if gradedPattern is the current pattern
     * @throws NullPointerException if either argument is null
     */
    private boolean isCurrent(String gradedPattern, GradeResult grade) {
        Objects.requireNonNull(gradedPattern, "gradedPattern");
        Objects.requireNonNull(grade, "grade");
        return gradedPattern.equals(pattern);
    }
}
