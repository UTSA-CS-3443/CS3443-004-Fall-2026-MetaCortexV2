/* *************************************************
 *  Purpose: Runs the Tutorial "Reset" flow: ask
 *           first, then clear one lesson's progress,
 *           and report a failed write (TUT-15).
 ************************************************* */

package com.regez.regezapp.controller;

import com.regez.core.model.content.Lesson;
import com.regez.core.model.tutorial.LessonProgress;
import java.io.UncheckedIOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Resets a lesson only after the learner confirms. The dialogs are
 * passed in, so the flow can be tested without a window.
 */
final class LessonResetFlow {
    private static final Logger LOG = System.getLogger(LessonResetFlow.class.getName());

    private final LessonProgress progress;
    private final Predicate<String> confirmReset;
    private final Consumer<Lesson> beforeReset;
    private final Runnable showResetFailed;

    /**
     * Creates the flow.
     *
     * @param progress the progress to reset
     * @param confirmReset shows the confirmation for a lesson title and
     *     returns true if the learner confirmed
     * @param beforeReset receives the lesson after the learner confirms
     *     and before any progress is cleared, for example to stop that
     *     lesson's grading so it cannot save an old pattern over the reset
     * @param showResetFailed tells the learner the reset could not be saved
     * @throws NullPointerException if any argument is null
     */
    LessonResetFlow(
            LessonProgress progress,
            Predicate<String> confirmReset,
            Consumer<Lesson> beforeReset,
            Runnable showResetFailed) {
        this.progress = Objects.requireNonNull(progress, "progress");
        this.confirmReset = Objects.requireNonNull(confirmReset, "confirmReset");
        this.beforeReset = Objects.requireNonNull(beforeReset, "beforeReset");
        this.showResetFailed = Objects.requireNonNull(showResetFailed, "showResetFailed");
    }

    /**
     * Asks to reset a lesson and, if confirmed, clears it. A failed write
     * is logged and reported rather than thrown; exercises cleared before
     * the failure stay cleared, so the caller should redraw either way.
     *
     * @param lesson the lesson to reset
     * @return true if the learner confirmed, so progress may have changed;
     *     false if they cancelled and nothing changed
     * @throws NullPointerException if lesson is null
     */
    boolean reset(Lesson lesson) {
        Objects.requireNonNull(lesson, "lesson");
        if (!confirmReset.test(lesson.title())) {
            return false;
        }
        beforeReset.accept(lesson);
        try {
            progress.reset(lesson);
        } catch (UncheckedIOException e) {
            LOG.log(Level.WARNING, "Could not reset progress for " + lesson.id(), e);
            showResetFailed.run();
        }
        return true;
    }
}
