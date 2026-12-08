/* *************************************************
 *  Purpose: Tests ExerciseGrader, which grades in the
 *           background, uses each exercise's match
 *           mode, drops cancelled results, including
 *           a Submit cancelled by an edit, and reports
 *           unexpected failures (TUT-6, TUT-7).
 ************************************************* */

package com.regez.regezapp.controller;

import static com.regez.regezapp.view.ExerciseFixtures.HEX_DIGIT;
import static com.regez.regezapp.view.ExerciseFixtures.LOWERCASE_ONLY_PATTERN;
import static com.regez.regezapp.view.ExerciseFixtures.PASSING_PATTERN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.model.content.Exercise;
import com.regez.core.model.content.TestString;
import com.regez.core.model.grading.ExerciseStatus;
import com.regez.core.model.grading.GradeResult;
import com.regez.core.model.grading.GradeTestCase;
import com.regez.core.model.grading.Grader;
import com.regez.core.model.grading.GradingHandle;
import com.regez.core.model.matching.MatchMode;
import com.regez.core.model.matching.MatchService;
import com.regez.core.model.storage.InMemoryProgressStore;
import com.regez.core.model.tutorial.ExerciseState;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class ExerciseGraderTest {

    private static final Executor SAME_THREAD = Runnable::run;
    private static final String UNANCHORED_HEX = "[0-9a-f]";

    private final List<GradeResult> delivered = new ArrayList<>();
    private final List<Runnable> queued = new ArrayList<>();
    private int failures;

    @Test
    void deliversTheGrade() {
        grader(SAME_THREAD, SAME_THREAD).grade(HEX_DIGIT, PASSING_PATTERN, delivered::add, this::countFailure);

        assertEquals(1, delivered.size());
        assertTrue(delivered.get(0).passed());
        assertEquals(0, failures);
    }

    @Test
    void fullMatchExerciseRejectsAPartialMatch() {
        grader(SAME_THREAD, SAME_THREAD)
                .grade(exercise(MatchMode.FULL_MATCH), UNANCHORED_HEX, delivered::add, this::countFailure);

        assertTrue(delivered.get(0).passed());
    }

    @Test
    void findExerciseAcceptsAPartialMatch() {
        grader(SAME_THREAD, SAME_THREAD)
                .grade(exercise(MatchMode.FIND), UNANCHORED_HEX, delivered::add, this::countFailure);

        assertFalse(delivered.get(0).passed());
    }

    @Test
    void gradeCancelledBeforeDeliveryIsDropped() {
        GradingHandle handle =
                grader(SAME_THREAD, queued::add).grade(HEX_DIGIT, PASSING_PATTERN, delivered::add, this::countFailure);

        handle.cancel();
        queued.forEach(Runnable::run);

        assertTrue(delivered.isEmpty());
    }

    @Test
    void gradeCancelledBeforeItStartsNeverRuns() {
        GradingHandle handle =
                grader(queued::add, SAME_THREAD).grade(HEX_DIGIT, PASSING_PATTERN, delivered::add, this::countFailure);

        handle.cancel();
        queued.forEach(Runnable::run);

        assertTrue(delivered.isEmpty());
        assertEquals(0, failures);
    }

    @Test
    void cancellingTwiceIsHarmless() {
        GradingHandle handle =
                grader(SAME_THREAD, SAME_THREAD).grade(HEX_DIGIT, PASSING_PATTERN, delivered::add, this::countFailure);

        handle.cancel();
        handle.cancel();
        GradingHandle.NONE.cancel();

        assertEquals(1, delivered.size());
    }

    @Test
    void unexpectedGradingErrorIsReportedNotThrown() {
        Grader broken = brokenGrader();

        new ExerciseGrader(broken, SAME_THREAD, SAME_THREAD)
                .grade(HEX_DIGIT, PASSING_PATTERN, delivered::add, this::countFailure);

        assertTrue(delivered.isEmpty());
        assertEquals(1, failures);
    }

    @Test
    void failedGradeCancelledBeforeDeliveryIsNotReported() {
        GradingHandle handle = new ExerciseGrader(brokenGrader(), SAME_THREAD, queued::add)
                .grade(HEX_DIGIT, PASSING_PATTERN, delivered::add, this::countFailure);

        handle.cancel();
        queued.forEach(Runnable::run);

        assertEquals(0, failures);
    }

    @Test
    void submitCancelledByAnEditIsDroppedEvenAfterThePatternIsTypedBack() {
        ExerciseGrader grader = grader(SAME_THREAD, queued::add);
        ExerciseState state = new ExerciseState(HEX_DIGIT, new InMemoryProgressStore());
        state.setPattern(PASSING_PATTERN);
        state.startSubmit(grader.grade(
                HEX_DIGIT, PASSING_PATTERN, result -> state.submit(PASSING_PATTERN, result), state::failSubmit));

        state.setPattern(LOWERCASE_ONLY_PATTERN);
        state.setPattern(PASSING_PATTERN);
        queued.forEach(Runnable::run);

        assertEquals(ExerciseStatus.NOT_STARTED, state.status());
        assertFalse(state.isSubmitting());
    }

    @Test
    void nullArgumentsAreRejected() {
        ExerciseGrader grader = grader(SAME_THREAD, SAME_THREAD);

        assertThrows(NullPointerException.class, () -> grader.grade(null, "a", delivered::add, this::countFailure));
        assertThrows(
                NullPointerException.class, () -> grader.grade(HEX_DIGIT, null, delivered::add, this::countFailure));
        assertThrows(NullPointerException.class, () -> grader.grade(HEX_DIGIT, "a", null, this::countFailure));
        assertThrows(NullPointerException.class, () -> grader.grade(HEX_DIGIT, "a", delivered::add, null));
        assertThrows(NullPointerException.class, () -> new ExerciseGrader(null, SAME_THREAD, SAME_THREAD));
        assertThrows(
                NullPointerException.class,
                () -> new ExerciseGrader(new Grader(new MatchService()), null, SAME_THREAD));
        assertThrows(
                NullPointerException.class,
                () -> new ExerciseGrader(new Grader(new MatchService()), SAME_THREAD, null));
    }

    /**
     * Builds a grader with the real core grader and the given threads.
     *
     * @param background runs the grading
     * @param resultThread runs the callbacks
     * @return the grader
     */
    private static ExerciseGrader grader(Executor background, Executor resultThread) {
        return new ExerciseGrader(new Grader(new MatchService()), background, resultThread);
    }

    /**
     * Builds an exercise where "ag" must not match, which a find-anywhere
     * pattern for one hex digit fails and a full-string match passes.
     *
     * @param mode the grading mode
     * @return the exercise
     */
    private static Exercise exercise(MatchMode mode) {
        return new Exercise(
                "4.1",
                "One hex digit",
                "Match exactly one hex digit.",
                mode,
                List.of(new TestString("a", "a is one hex digit.")),
                List.of(new TestString("ag", "ag is more than one character.")),
                null,
                "^[0-9a-f]$",
                null);
    }

    /** @return a grader that always throws, as a bug in grading would */
    private static Grader brokenGrader() {
        return new Grader(new MatchService()) {
            @Override
            public GradeResult grade(
                    String regex, int flags, List<GradeTestCase> testCases, MatchMode mode, AtomicBoolean cancelFlag) {
                throw new IllegalStateException("Simulated grading bug");
            }
        };
    }

    /** Counts a reported grading failure. */
    private void countFailure() {
        failures++;
    }
}
