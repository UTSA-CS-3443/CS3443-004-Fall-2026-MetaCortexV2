/* *************************************************
 *  Purpose: Grades exercise patterns off the JavaFX
 *           thread and hands the result back on it,
 *           dropping results that were superseded
 *           (TUT-6).
 ************************************************* */

package com.regez.regezapp.controller;

import com.regez.core.model.content.Exercise;
import com.regez.core.model.grading.GradeResult;
import com.regez.core.model.grading.Grader;
import com.regez.core.model.matching.MatchService;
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
 * patterns are graded with no flags set (TUT-5). The app's grader runs
 * grades one at a time on one daemon thread.
 */
public final class ExerciseGrader {
    private static final Logger LOG = System.getLogger(ExerciseGrader.class.getName());
    private static final int NO_FLAGS = 0;
    private static final String THREAD_NAME = "regez-grade";

    /** Stops a grade that is queued or running and drops its result. */
    @FunctionalInterface
    public interface GradingHandle {
        /** A handle for no grade, which does nothing when cancelled. */
        GradingHandle NONE = () -> {};

        /** Cancels the grade. Calling it again, or after the result arrived, does nothing. */
        void cancel();
    }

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
     * @param resultThread runs the result and failure callbacks
     * @throws NullPointerException if any argument is null
     */
    ExerciseGrader(Grader grader, Executor background, Executor resultThread) {
        this.grader = Objects.requireNonNull(grader, "grader");
        this.background = Objects.requireNonNull(background, "background");
        this.resultThread = Objects.requireNonNull(resultThread, "resultThread");
    }

    /**
     * Grades a pattern against an exercise's test strings. Exactly one of
     * the callbacks runs on the result thread, unless the handle is
     * cancelled first.
     *
     * @param exercise the exercise
     * @param pattern the pattern to grade
     * @param onResult receives the grade
     * @param onFailed runs instead if grading failed unexpectedly
     * @return a handle that cancels the grading and drops its result
     * @throws NullPointerException if any argument is null
     */
    public GradingHandle grade(Exercise exercise, String pattern, Consumer<GradeResult> onResult, Runnable onFailed) {
        Objects.requireNonNull(exercise, "exercise");
        Objects.requireNonNull(pattern, "pattern");
        Objects.requireNonNull(onResult, "onResult");
        Objects.requireNonNull(onFailed, "onFailed");
        AtomicBoolean isCancelled = new AtomicBoolean();
        background.execute(() -> {
            if (isCancelled.get()) {
                return;
            }
            GradeResult result = runGrader(exercise, pattern, isCancelled);
            Runnable callback = result == null ? onFailed : () -> onResult.accept(result);
            resultThread.execute(() -> {
                if (!isCancelled.get()) {
                    callback.run();
                }
            });
        });
        return () -> isCancelled.set(true);
    }

    /**
     * Runs the grader. Anything it throws is a bug in grading, so it is
     * logged and reported as a failure instead of killing the grading
     * thread and leaving the exercise without feedback.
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
