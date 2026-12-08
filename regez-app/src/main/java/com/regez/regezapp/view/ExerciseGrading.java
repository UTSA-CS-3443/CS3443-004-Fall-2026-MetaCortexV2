/* *************************************************
 *  Purpose: How an exercise pane asks for a pattern
 *           to be graded, so the Tutorial controller
 *           decides where and on which thread grading
 *           runs (TUT-6).
 ************************************************* */

package com.regez.regezapp.view;

import com.regez.core.model.content.Exercise;
import com.regez.core.model.grading.GradeResult;
import com.regez.core.model.grading.GradingHandle;
import java.util.function.Consumer;

/** Grades a pattern against an exercise in the background and calls back on the JavaFX thread. */
@FunctionalInterface
public interface ExerciseGrading {

    /**
     * Grades a pattern against an exercise's test strings. Exactly one of
     * the callbacks runs on the JavaFX thread, unless the handle is
     * cancelled first.
     *
     * @param exercise the exercise
     * @param pattern the pattern to grade
     * @param onResult receives the grade
     * @param onFailed runs instead if grading failed unexpectedly
     * @return a handle that cancels the grading and drops its result
     * @throws NullPointerException if any argument is null
     */
    GradingHandle grade(Exercise exercise, String pattern, Consumer<GradeResult> onResult, Runnable onFailed);
}
