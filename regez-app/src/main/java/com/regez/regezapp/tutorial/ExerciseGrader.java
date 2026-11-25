/* *************************************************
 *  Purpose: Grades exercise patterns off the JavaFX
 *           thread and hands the result back on it,
 *           dropping results that were superseded
 *           (TUT-6).
 ************************************************* */

package com.regez.regezapp.tutorial;

import com.regez.core.content.Exercise;
import com.regez.core.grading.GradeResult;
import com.regez.core.grading.Grader;
import com.regez.core.matching.MatchService;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import javafx.application.Platform;

/**
 * Runs {@link Grader} in the background, since a runaway pattern can take
 * up to the match timeout. Exercises use inline flags such as (?i), so
 * patterns are graded with no flags set (TUT-5).
 */
final class ExerciseGrader {
    private static final Logger LOG = System.getLogger(ExerciseGrader.class.getName());
    private static final int NO_FLAGS = 0;
    private static final String THREAD_NAME = "regez-grade";

    private final Grader grader;
    private final Executor background;
    private final Executor resultThread;

    /**
     * Creates a grader that runs on its own daemon thread and delivers
     * results on the JavaFX thread.
     */
    ExerciseGrader() {
        this(new Grader(new MatchService()), newBackgroundThread(), Platform::runLater);
    }

    /**
     * Creates a grader with the given threads, so tests can run it in
     * the calling thread.
     *
     * @param grader the grader to run
     * @param background runs the grading
     * @param resultThread runs the result callback
     * @throws NullPointerException if any argument is null
     */
    ExerciseGrader(Grader grader, Executor background, Executor resultThread) {
        this.grader = Objects.requireNonNull(grader, "grader");
        this.background = Objects.requireNonNull(background, "background");
        this.resultThread = Objects.requireNonNull(resultThread, "resultThread");
    }

    /**
     * Grades a pattern against an exercise's test strings.
     *
     * @param exercise the exercise
     * @param pattern the pattern to grade
     * @param onResult receives the grade, unless the returned handle was
     *     cancelled first
     * @return a handle that cancels the grading and drops its result
     * @throws NullPointerException if any argument is null
     */
    Runnable grade(Exercise exercise, String pattern, Consumer<GradeResult> onResult) {
        Objects.requireNonNull(exercise, "exercise");
        Objects.requireNonNull(pattern, "pattern");
        Objects.requireNonNull(onResult, "onResult");
        AtomicBoolean isCancelled = new AtomicBoolean();
        background.execute(() -> {
            GradeResult result = runGrader(exercise, pattern, isCancelled);
            if (result == null || isCancelled.get()) {
                return;
            }
            resultThread.execute(() -> {
                if (!isCancelled.get()) {
                    onResult.accept(result);
                }
            });
        });
        return () -> isCancelled.set(true);
    }

    /**
     * Runs the grader, logging anything unexpected instead of letting it
     * kill the grading thread.
     *
     * @param exercise the exercise
     * @param pattern the pattern to grade
     * @param isCancelled set when the result is no longer wanted
     * @return the grade, or null if grading failed unexpectedly
     */
    private GradeResult runGrader(Exercise exercise, String pattern, AtomicBoolean isCancelled) {
        try {
            return grader.grade(pattern, NO_FLAGS, exercise.toGradeTestCases(), exercise.matchMode(), isCancelled);
        } catch (RuntimeException e) {
            LOG.log(Level.ERROR, "Grading failed for exercise " + exercise.id(), e);
            return null;
        }
    }

    /** @return a single daemon thread for grading, so it never keeps the app open */
    private static ExecutorService newBackgroundThread() {
        return Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, THREAD_NAME);
            thread.setDaemon(true);
            return thread;
        });
    }
}
