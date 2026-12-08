/* *************************************************
 *  Purpose: Tests LessonResetFlow, the Tutorial
 *           "Reset" flow that asks first, clears one
 *           lesson, and reports a failed write (TUT-15).
 ************************************************* */

package com.regez.regezapp.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.model.content.Exercise;
import com.regez.core.model.content.Lesson;
import com.regez.core.model.content.TestString;
import com.regez.core.model.grading.ExerciseStatus;
import com.regez.core.model.grading.LessonStatus;
import com.regez.core.model.matching.MatchMode;
import com.regez.core.model.storage.ExerciseProgress;
import com.regez.core.model.storage.InMemoryProgressStore;
import com.regez.core.model.storage.ProgressStore;
import com.regez.core.model.tutorial.LessonProgress;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LessonResetFlowTest {

    private static final Lesson QUANTIFIERS = lesson("lesson-04", "Quantifiers", "4.1", "4.2");
    private static final Lesson ANCHORS = lesson("lesson-05", "Anchors", "5.1");

    private final ProgressStore store = new InMemoryProgressStore();
    private final LessonProgress progress = new LessonProgress(store);
    private final List<String> askedTitles = new ArrayList<>();
    private int failureReports;
    private final List<Lesson> stoppedLessons = new ArrayList<>();
    private boolean wasClearedBeforeStop;

    @BeforeEach
    void saveSomeProgress() {
        store.save("4.1", ExerciseStatus.SOLVED, "a+");
        store.save("4.2", ExerciseStatus.IN_PROGRESS, "b*");
        store.save("5.1", ExerciseStatus.SOLVED, "^c");
    }

    @Test
    void cancellingLeavesProgressUnchanged() {
        boolean isConfirmed = flowAnswering(false).reset(QUANTIFIERS);

        assertFalse(isConfirmed);
        assertEquals(new ExerciseProgress(ExerciseStatus.SOLVED, "a+"), store.get("4.1"));
        assertEquals(new ExerciseProgress(ExerciseStatus.IN_PROGRESS, "b*"), store.get("4.2"));
    }

    @Test
    void confirmingClearsOnlyThatLesson() {
        boolean isConfirmed = flowAnswering(true).reset(QUANTIFIERS);

        assertTrue(isConfirmed);
        assertEquals(LessonStatus.NOT_STARTED, progress.statusOf(QUANTIFIERS));
        assertEquals(LessonStatus.DONE, progress.statusOf(ANCHORS));
        assertEquals(0, failureReports);
    }

    @Test
    void workIsStoppedForTheResetLessonAfterConfirmingAndBeforeClearing() {
        flowAnswering(true).reset(QUANTIFIERS);

        assertEquals(List.of(QUANTIFIERS), stoppedLessons);
        assertFalse(wasClearedBeforeStop);
    }

    @Test
    void cancellingStopsNothing() {
        flowAnswering(false).reset(QUANTIFIERS);

        assertEquals(List.of(), stoppedLessons);
    }

    @Test
    void confirmationIsAskedWithTheLessonTitle() {
        flowAnswering(false).reset(QUANTIFIERS);

        assertEquals(List.of("Quantifiers"), askedTitles);
    }

    @Test
    void failedWriteIsReportedNotThrown() {
        ProgressStore failing = new ProgressStore() {
            @Override
            public ExerciseProgress get(String exerciseId) {
                return store.get(exerciseId);
            }

            @Override
            public void save(String exerciseId, ExerciseStatus status, String lastPattern) {
                throw new UncheckedIOException(new IOException("Simulated write failure"));
            }
        };
        LessonResetFlow flow =
                new LessonResetFlow(new LessonProgress(failing), this::answerYes, this::countStop, this::countFailure);

        boolean isConfirmed = flow.reset(QUANTIFIERS);

        assertTrue(isConfirmed);
        assertEquals(List.of(QUANTIFIERS), stoppedLessons);
        assertEquals(1, failureReports);
        assertEquals(LessonStatus.IN_PROGRESS, progress.statusOf(QUANTIFIERS));
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThrows(
                NullPointerException.class,
                () -> new LessonResetFlow(null, this::answerYes, this::countStop, this::countFailure));
        assertThrows(
                NullPointerException.class,
                () -> new LessonResetFlow(progress, null, this::countStop, this::countFailure));
        assertThrows(
                NullPointerException.class,
                () -> new LessonResetFlow(progress, this::answerYes, this::countStop, null));
        assertThrows(
                NullPointerException.class,
                () -> new LessonResetFlow(progress, this::answerYes, null, this::countFailure));
        assertThrows(NullPointerException.class, () -> flowAnswering(true).reset(null));
    }

    /**
     * Builds a flow whose confirmation always gives the same answer and
     * records the title it was asked about.
     *
     * @param answer what the learner "chooses"
     * @return the flow
     */
    private LessonResetFlow flowAnswering(boolean answer) {
        return new LessonResetFlow(
                progress,
                title -> {
                    askedTitles.add(title);
                    return answer;
                },
                this::countStop,
                this::countFailure);
    }

    /**
     * A confirmation that always agrees.
     *
     * @param title the lesson title asked about
     * @return true
     */
    private boolean answerYes(String title) {
        return true;
    }

    /**
     * Records a request to stop a lesson's work before the reset, noting
     * whether progress was already cleared.
     *
     * @param lesson the lesson whose work is stopped
     */
    private void countStop(Lesson lesson) {
        stoppedLessons.add(lesson);
        wasClearedBeforeStop = progress.statusOf(QUANTIFIERS) == LessonStatus.NOT_STARTED;
    }

    /** Counts a reported reset failure. */
    private void countFailure() {
        failureReports++;
    }

    /**
     * Builds a lesson whose exercises have the given ids.
     *
     * @param id the lesson id
     * @param title the lesson title
     * @param exerciseIds the exercise ids, in order
     * @return the lesson
     */
    private static Lesson lesson(String id, String title, String... exerciseIds) {
        TestString sample = new TestString("a", "Should be handled.");
        List<Exercise> exercises = List.of(exerciseIds).stream()
                .map(exerciseId -> new Exercise(
                        exerciseId,
                        "Exercise " + exerciseId,
                        "Prompt.",
                        MatchMode.FIND,
                        List.of(sample),
                        List.of(sample),
                        null,
                        "a",
                        null))
                .toList();
        return new Lesson(id, title, "Explanation.", exercises);
    }
}
