/* *************************************************
 *  Purpose: Tests ExerciseState: loading saved
 *           progress, saving the pattern when graded,
 *           the Submit rules, and the running Submit
 *           shared by every pane (TUT-11, TUT-15).
 ************************************************* */

package com.regez.regezapp.controller;

import static com.regez.regezapp.controller.ExerciseFixtures.HEX_DIGIT;
import static com.regez.regezapp.controller.ExerciseFixtures.INVALID_PATTERN;
import static com.regez.regezapp.controller.ExerciseFixtures.LOWERCASE_ONLY_PATTERN;
import static com.regez.regezapp.controller.ExerciseFixtures.PASSING_PATTERN;
import static com.regez.regezapp.controller.ExerciseFixtures.grade;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.model.grading.ExerciseStatus;
import com.regez.core.model.grading.Grader;
import com.regez.core.model.matching.MatchService;
import com.regez.core.model.storage.ExerciseProgress;
import com.regez.core.model.storage.InMemoryProgressStore;
import com.regez.core.model.storage.JsonProgressStore;
import com.regez.core.model.storage.ProgressStore;
import com.regez.regezapp.controller.ExerciseGrader.GradingHandle;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExerciseStateTest {

    private final ProgressStore store = new InMemoryProgressStore();

    @Test
    void loadsSavedStatusAndPattern() {
        store.save(HEX_DIGIT.id(), ExerciseStatus.IN_PROGRESS, "[a-f]");

        ExerciseState state = new ExerciseState(HEX_DIGIT, store);

        assertEquals(ExerciseStatus.IN_PROGRESS, state.status());
        assertEquals("[a-f]", state.pattern());
        assertNull(state.result());
    }

    @Test
    void typingDoesNotChangeStatusOrSave() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);

        state.setPattern(PASSING_PATTERN);

        assertEquals(ExerciseStatus.NOT_STARTED, state.status());
        assertEquals("", store.get(HEX_DIGIT.id()).lastPattern());
    }

    @Test
    void gradedPatternIsSavedWithoutChangingStatus() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.setPattern(PASSING_PATTERN);

        assertTrue(state.recordResult(PASSING_PATTERN, grade(PASSING_PATTERN)));

        assertEquals(new ExerciseProgress(ExerciseStatus.NOT_STARTED, PASSING_PATTERN), store.get(HEX_DIGIT.id()));
        assertEquals(4, state.result().passedTests());
    }

    @Test
    void unchangedPatternIsNotSavedAgain() {
        CountingStore counting = new CountingStore(store);
        ExerciseState state = new ExerciseState(HEX_DIGIT, counting);

        state.recordResult("", grade(""));
        state.setPattern(PASSING_PATTERN);
        state.recordResult(PASSING_PATTERN, grade(PASSING_PATTERN));
        state.recordResult(PASSING_PATTERN, grade(PASSING_PATTERN));

        assertEquals(1, counting.saves);
    }

    @Test
    void previousGradeStaysShownWhileTheNewPatternIsGraded() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.setPattern(PASSING_PATTERN);
        state.recordResult(PASSING_PATTERN, grade(PASSING_PATTERN));

        state.setPattern(LOWERCASE_ONLY_PATTERN);

        assertEquals(4, state.result().passedTests());
    }

    @Test
    void failedPatternSaveIsReportedUntilASaveWorks() {
        ExerciseState failing = new ExerciseState(HEX_DIGIT, failingStore());
        failing.setPattern(PASSING_PATTERN);
        failing.recordResult(PASSING_PATTERN, grade(PASSING_PATTERN));
        ExerciseState working = new ExerciseState(HEX_DIGIT, store);
        working.setPattern(PASSING_PATTERN);
        working.recordResult(PASSING_PATTERN, grade(PASSING_PATTERN));

        assertTrue(failing.isSaveFailing());
        assertFalse(working.isSaveFailing());
    }

    @Test
    void savePatternStoresAnEditWhoseGradeNeverArrived() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.setPattern(PASSING_PATTERN);

        state.savePattern();

        assertEquals(new ExerciseProgress(ExerciseStatus.NOT_STARTED, PASSING_PATTERN), store.get(HEX_DIGIT.id()));
    }

    @Test
    void failedSaveIsRetriedAndClearedOnTheSameExercise() {
        SwitchableStore switchable = new SwitchableStore(store);
        ExerciseState state = new ExerciseState(HEX_DIGIT, switchable);
        state.setPattern(PASSING_PATTERN);
        switchable.isFailing = true;
        state.recordResult(PASSING_PATTERN, grade(PASSING_PATTERN));
        boolean wasFailing = state.isSaveFailing();

        switchable.isFailing = false;
        state.recordResult(PASSING_PATTERN, grade(PASSING_PATTERN));

        assertTrue(wasFailing);
        assertFalse(state.isSaveFailing());
        assertEquals(PASSING_PATTERN, store.get(HEX_DIGIT.id()).lastPattern());
    }

    @Test
    void revertingToTheSavedPatternClearsTheSaveWarning() {
        SwitchableStore switchable = new SwitchableStore(store);
        ExerciseState state = new ExerciseState(HEX_DIGIT, switchable);
        switchable.isFailing = true;
        state.setPattern(PASSING_PATTERN);
        state.recordResult(PASSING_PATTERN, grade(PASSING_PATTERN));

        state.setPattern("");
        state.recordResult("", grade(""));

        assertFalse(state.isSaveFailing());
    }

    @Test
    void submitClearsAnEarlierSaveWarning() {
        SwitchableStore switchable = new SwitchableStore(store);
        ExerciseState state = new ExerciseState(HEX_DIGIT, switchable);
        state.setPattern(PASSING_PATTERN);
        switchable.isFailing = true;
        state.recordResult(PASSING_PATTERN, grade(PASSING_PATTERN));

        switchable.isFailing = false;
        state.submit(PASSING_PATTERN, grade(PASSING_PATTERN));

        assertFalse(state.isSaveFailing());
    }

    @Test
    void clearResultForgetsTheGrade() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.setPattern(PASSING_PATTERN);
        state.recordResult(PASSING_PATTERN, grade(PASSING_PATTERN));

        state.clearResult();

        assertNull(state.result());
    }

    @Test
    void submitWithATimedOutGradeIsInProgress() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.setPattern(PASSING_PATTERN);

        state.submit(PASSING_PATTERN, ExerciseFixtures.timedOut());

        assertEquals(ExerciseStatus.IN_PROGRESS, state.status());
    }

    @Test
    void gradeForAnOlderPatternIsIgnored() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.setPattern(PASSING_PATTERN);

        assertFalse(state.recordResult(LOWERCASE_ONLY_PATTERN, grade(LOWERCASE_ONLY_PATTERN)));
        assertFalse(state.submit(LOWERCASE_ONLY_PATTERN, grade(LOWERCASE_ONLY_PATTERN)));

        assertNull(state.result());
        assertEquals(ExerciseStatus.NOT_STARTED, state.status());
    }

    @Test
    void submitWithEveryCasePassingSolves() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.setPattern(PASSING_PATTERN);

        assertTrue(state.submit(PASSING_PATTERN, grade(PASSING_PATTERN)));

        assertEquals(ExerciseStatus.SOLVED, state.status());
        assertEquals(new ExerciseProgress(ExerciseStatus.SOLVED, PASSING_PATTERN), store.get(HEX_DIGIT.id()));
    }

    @Test
    void submittingTheExercisesOwnSolutionSolves() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        String solution = HEX_DIGIT.solution();
        state.setPattern(solution);

        assertTrue(state.submit(solution, grade(solution)));

        assertEquals(ExerciseStatus.SOLVED, state.status());
        assertEquals(new ExerciseProgress(ExerciseStatus.SOLVED, solution), store.get(HEX_DIGIT.id()));
    }

    @Test
    void submitWithAFailingCaseIsInProgress() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.setPattern(LOWERCASE_ONLY_PATTERN);

        state.submit(LOWERCASE_ONLY_PATTERN, grade(LOWERCASE_ONLY_PATTERN));

        assertEquals(ExerciseStatus.IN_PROGRESS, state.status());
    }

    @Test
    void submitWithInvalidPatternIsInProgress() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.setPattern(INVALID_PATTERN);

        state.submit(INVALID_PATTERN, grade(INVALID_PATTERN));

        assertEquals(ExerciseStatus.IN_PROGRESS, state.status());
    }

    @Test
    void submitWithEmptyPatternChangesNothing() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);

        state.submit("", grade(""));

        assertEquals(ExerciseStatus.NOT_STARTED, state.status());
    }

    @Test
    void solvedStaysAfterEditingAndSubmittingAFailingPattern() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.setPattern(PASSING_PATTERN);
        state.submit(PASSING_PATTERN, grade(PASSING_PATTERN));

        state.setPattern(LOWERCASE_ONLY_PATTERN);
        state.recordResult(LOWERCASE_ONLY_PATTERN, grade(LOWERCASE_ONLY_PATTERN));
        state.submit(LOWERCASE_ONLY_PATTERN, grade(LOWERCASE_ONLY_PATTERN));

        assertEquals(ExerciseStatus.SOLVED, state.status());
        assertEquals(new ExerciseProgress(ExerciseStatus.SOLVED, LOWERCASE_ONLY_PATTERN), store.get(HEX_DIGIT.id()));
    }

    @Test
    void solvedStatusAndLastPatternSurviveARestart(@TempDir Path tempDir) {
        Path file = tempDir.resolve("progress.json");
        ExerciseState state = new ExerciseState(HEX_DIGIT, new JsonProgressStore(file));
        state.setPattern(PASSING_PATTERN);
        state.submit(PASSING_PATTERN, grade(PASSING_PATTERN));

        ExerciseState reopened = new ExerciseState(HEX_DIGIT, new JsonProgressStore(file));

        assertEquals(ExerciseStatus.SOLVED, reopened.status());
        assertEquals(PASSING_PATTERN, reopened.pattern());
    }

    @Test
    void failedSubmitSaveKeepsOldStatusAndIsReported() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, failingStore());
        state.setPattern(PASSING_PATTERN);

        boolean isAttempted = state.submit(PASSING_PATTERN, grade(PASSING_PATTERN));

        assertTrue(isAttempted);
        assertTrue(state.isSubmitSaveFailing());
        assertEquals(ExerciseStatus.NOT_STARTED, state.status());
    }

    @Test
    void submitThatSavesReportsNoFailure() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.setPattern(PASSING_PATTERN);

        state.submit(PASSING_PATTERN, grade(PASSING_PATTERN));

        assertFalse(state.isSubmitSaveFailing());
    }

    @Test
    void submitThatSavesClearsAnEarlierSubmitFailure() {
        SwitchableStore switchable = new SwitchableStore(store);
        ExerciseState state = new ExerciseState(HEX_DIGIT, switchable);
        state.setPattern(PASSING_PATTERN);
        switchable.isFailing = true;
        state.submit(PASSING_PATTERN, grade(PASSING_PATTERN));

        switchable.isFailing = false;
        state.submit(PASSING_PATTERN, grade(PASSING_PATTERN));

        assertFalse(state.isSubmitSaveFailing());
        assertEquals(ExerciseStatus.SOLVED, state.status());
    }

    @Test
    void editingThePatternClearsASubmitFailure() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, failingStore());
        state.setPattern(PASSING_PATTERN);
        state.submit(PASSING_PATTERN, grade(PASSING_PATTERN));

        state.setPattern(LOWERCASE_ONLY_PATTERN);

        assertFalse(state.isSubmitSaveFailing());
    }

    @Test
    void submitGradeForAnOlderPatternLeavesNoFailure() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, failingStore());
        state.setPattern(PASSING_PATTERN);

        state.submit(LOWERCASE_ONLY_PATTERN, grade(LOWERCASE_ONLY_PATTERN));

        assertFalse(state.isSubmitSaveFailing());
    }

    @Test
    void failedPatternSaveIsNotThrown() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, failingStore());
        state.setPattern(PASSING_PATTERN);

        assertTrue(state.recordResult(PASSING_PATTERN, grade(PASSING_PATTERN)));
    }

    @Test
    void nullArgumentsAreRejected() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);

        assertThrows(NullPointerException.class, () -> new ExerciseState(null, store));
        assertThrows(NullPointerException.class, () -> new ExerciseState(HEX_DIGIT, null));
        assertThrows(NullPointerException.class, () -> state.setPattern(null));
        assertThrows(NullPointerException.class, () -> state.recordResult(null, grade("")));
        assertThrows(NullPointerException.class, () -> state.submit("", null));
        assertThrows(NullPointerException.class, () -> state.startSubmit(null));
    }

    @Test
    void submitCancelledByAnEditIsDroppedEvenAfterThePatternIsTypedBack() {
        List<Runnable> queuedResults = new ArrayList<>();
        ExerciseGrader grader = new ExerciseGrader(new Grader(new MatchService()), Runnable::run, queuedResults::add);
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.setPattern(PASSING_PATTERN);
        state.startSubmit(grader.grade(
                HEX_DIGIT, PASSING_PATTERN, result -> state.submit(PASSING_PATTERN, result), state::failSubmit));

        state.setPattern(LOWERCASE_ONLY_PATTERN);
        state.setPattern(PASSING_PATTERN);
        queuedResults.forEach(Runnable::run);

        assertEquals(ExerciseStatus.NOT_STARTED, state.status());
        assertFalse(state.isSubmitting());
    }

    @Test
    void startedSubmitRunsUntilItsResultIsApplied() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.setPattern(PASSING_PATTERN);

        state.startSubmit(new RecordingHandle());
        assertTrue(state.isSubmitting());

        state.submit(PASSING_PATTERN, grade(PASSING_PATTERN));
        assertFalse(state.isSubmitting());
    }

    @Test
    void editingThePatternCancelsTheRunningSubmit() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.setPattern(PASSING_PATTERN);
        RecordingHandle handle = new RecordingHandle();
        state.startSubmit(handle);

        state.setPattern(LOWERCASE_ONLY_PATTERN);

        assertTrue(handle.isCancelled);
        assertFalse(state.isSubmitting());
    }

    @Test
    void startingASubmitCancelsOneStillRunning() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.setPattern(PASSING_PATTERN);
        RecordingHandle first = new RecordingHandle();
        state.startSubmit(first);

        state.startSubmit(new RecordingHandle());

        assertTrue(first.isCancelled);
        assertTrue(state.isSubmitting());
    }

    @Test
    void cancelSubmitStopsTheRunningSubmit() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        RecordingHandle handle = new RecordingHandle();
        state.startSubmit(handle);

        state.cancelSubmit();

        assertTrue(handle.isCancelled);
        assertFalse(state.isSubmitting());
    }

    @Test
    void cancelSubmitWithNothingRunningChangesNothing() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);

        state.cancelSubmit();

        assertFalse(state.isSubmitting());
        assertEquals(ExerciseStatus.NOT_STARTED, state.status());
    }

    @Test
    void submitGradeForAnOlderPatternStillEndsTheSubmit() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.setPattern(PASSING_PATTERN);
        state.startSubmit(new RecordingHandle());

        state.submit(LOWERCASE_ONLY_PATTERN, grade(LOWERCASE_ONLY_PATTERN));

        assertFalse(state.isSubmitting());
    }

    @Test
    void failedSubmitGradingIsReportedAndForgetsTheGrade() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.setPattern(PASSING_PATTERN);
        state.recordResult(PASSING_PATTERN, grade(PASSING_PATTERN));
        state.startSubmit(new RecordingHandle());

        state.failSubmit();

        assertTrue(state.isSubmitGradingFailing());
        assertFalse(state.isSubmitting());
        assertNull(state.result());
        assertEquals(ExerciseStatus.NOT_STARTED, state.status());
    }

    @Test
    void editingThePatternClearsASubmitGradingFailure() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.startSubmit(new RecordingHandle());
        state.failSubmit();

        state.setPattern(LOWERCASE_ONLY_PATTERN);

        assertFalse(state.isSubmitGradingFailing());
    }

    @Test
    void startingASubmitClearsASubmitGradingFailure() {
        ExerciseState state = new ExerciseState(HEX_DIGIT, store);
        state.startSubmit(new RecordingHandle());
        state.failSubmit();

        state.startSubmit(new RecordingHandle());

        assertFalse(state.isSubmitGradingFailing());
    }

    /** A grading handle that records whether it was cancelled. */
    private static final class RecordingHandle implements GradingHandle {
        private boolean isCancelled;

        /** Records the cancel. */
        @Override
        public void cancel() {
            isCancelled = true;
        }
    }

    /** A store whose writes can be made to fail and then work again. */
    private static final class SwitchableStore implements ProgressStore {
        private final ProgressStore delegate;
        private boolean isFailing;

        /** @param delegate the store that receives every call that does not fail */
        SwitchableStore(ProgressStore delegate) {
            this.delegate = delegate;
        }

        @Override
        public ExerciseProgress get(String exerciseId) {
            return delegate.get(exerciseId);
        }

        @Override
        public void save(String exerciseId, ExerciseStatus status, String lastPattern) {
            if (isFailing) {
                throw new UncheckedIOException(new IOException("Simulated write failure"));
            }
            delegate.save(exerciseId, status, lastPattern);
        }
    }

    /** A store that counts writes and passes them on. */
    private static final class CountingStore implements ProgressStore {
        private final ProgressStore delegate;
        private int saves;

        /** @param delegate the store that receives every call */
        CountingStore(ProgressStore delegate) {
            this.delegate = delegate;
        }

        @Override
        public ExerciseProgress get(String exerciseId) {
            return delegate.get(exerciseId);
        }

        @Override
        public void save(String exerciseId, ExerciseStatus status, String lastPattern) {
            saves++;
            delegate.save(exerciseId, status, lastPattern);
        }
    }

    /** @return a store that reads normally but fails every write */
    private ProgressStore failingStore() {
        return new ProgressStore() {
            @Override
            public ExerciseProgress get(String exerciseId) {
                return store.get(exerciseId);
            }

            @Override
            public void save(String exerciseId, ExerciseStatus status, String lastPattern) {
                throw new UncheckedIOException(new IOException("Simulated write failure"));
            }
        };
    }
}
