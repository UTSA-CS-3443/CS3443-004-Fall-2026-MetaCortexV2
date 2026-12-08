/* *************************************************
 *  Purpose: Tests LessonProgress: lesson statuses,
 *           solved counts, reset (including a write
 *           failing partway), and that progress
 *           read through it survives a restart.
 ************************************************* */
package com.regez.core.model.tutorial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.regez.core.model.content.Exercise;
import com.regez.core.model.content.Lesson;
import com.regez.core.model.content.TestString;
import com.regez.core.model.grading.ExerciseStatus;
import com.regez.core.model.grading.LessonStatus;
import com.regez.core.model.matching.MatchMode;
import com.regez.core.model.storage.ExerciseProgress;
import com.regez.core.model.storage.InMemoryProgressStore;
import com.regez.core.model.storage.JsonProgressStore;
import com.regez.core.model.storage.ProgressStore;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LessonProgressTest {

    private static final Lesson LESSON_ONE = lesson("lesson-01", "1.1", "1.2", "1.3");
    private static final Lesson LESSON_TWO = lesson("lesson-02", "2.1", "2.2");

    private final ProgressStore store = new InMemoryProgressStore();
    private final LessonProgress progress = new LessonProgress(store);

    @Test
    void untouchedLessonIsNotStartedWithNothingSolved() {
        assertEquals(LessonStatus.NOT_STARTED, progress.statusOf(LESSON_ONE));
        assertEquals(0, progress.solvedCount(LESSON_ONE));
    }

    @Test
    void oneSubmittedExerciseMakesLessonInProgress() {
        store.save("1.2", ExerciseStatus.IN_PROGRESS, "a+");

        assertEquals(LessonStatus.IN_PROGRESS, progress.statusOf(LESSON_ONE));
        assertEquals(0, progress.solvedCount(LESSON_ONE));
    }

    @Test
    void someSolvedExercisesCountButLessonStaysInProgress() {
        store.save("1.1", ExerciseStatus.SOLVED, "a");
        store.save("1.3", ExerciseStatus.SOLVED, "c");

        assertEquals(LessonStatus.IN_PROGRESS, progress.statusOf(LESSON_ONE));
        assertEquals(2, progress.solvedCount(LESSON_ONE));
    }

    @Test
    void allSolvedExercisesMakeLessonDone() {
        store.save("2.1", ExerciseStatus.SOLVED, "x");
        store.save("2.2", ExerciseStatus.SOLVED, "y");

        assertEquals(LessonStatus.DONE, progress.statusOf(LESSON_TWO));
        assertEquals(2, progress.solvedCount(LESSON_TWO));
    }

    @Test
    void resetClearsOnlyThatLesson() {
        store.save("1.1", ExerciseStatus.SOLVED, "a");
        store.save("1.2", ExerciseStatus.IN_PROGRESS, "b");
        store.save("2.1", ExerciseStatus.SOLVED, "x");

        progress.reset(LESSON_ONE);

        assertEquals(LessonStatus.NOT_STARTED, progress.statusOf(LESSON_ONE));
        assertEquals(new ExerciseProgress(ExerciseStatus.NOT_STARTED, ""), store.get("1.1"));
        assertEquals(new ExerciseProgress(ExerciseStatus.NOT_STARTED, ""), store.get("1.2"));
        assertEquals(new ExerciseProgress(ExerciseStatus.SOLVED, "x"), store.get("2.1"));
    }

    @Test
    void statusesAndResetSurviveARestart(@TempDir Path tempDir) {
        Path file = tempDir.resolve("progress.json");
        ProgressStore first = new JsonProgressStore(file);
        first.save("2.1", ExerciseStatus.SOLVED, "x");
        first.save("2.2", ExerciseStatus.SOLVED, "y");
        first.save("1.1", ExerciseStatus.IN_PROGRESS, "a");
        new LessonProgress(first).reset(LESSON_TWO);

        LessonProgress afterRestart = new LessonProgress(new JsonProgressStore(file));

        assertEquals(LessonStatus.NOT_STARTED, afterRestart.statusOf(LESSON_TWO));
        assertEquals(LessonStatus.IN_PROGRESS, afterRestart.statusOf(LESSON_ONE));
    }

    @Test
    void failedWritePartwayKeepsEarlierExercisesClearedAndPropagates() {
        store.save("1.1", ExerciseStatus.SOLVED, "a");
        store.save("1.2", ExerciseStatus.SOLVED, "b");
        store.save("1.3", ExerciseStatus.SOLVED, "c");
        LessonProgress failing = new LessonProgress(new FailingOnIdStore(store, "1.2"));

        assertThrows(UncheckedIOException.class, () -> failing.reset(LESSON_ONE));

        assertEquals(new ExerciseProgress(ExerciseStatus.NOT_STARTED, ""), store.get("1.1"));
        assertEquals(new ExerciseProgress(ExerciseStatus.SOLVED, "b"), store.get("1.2"));
        assertEquals(new ExerciseProgress(ExerciseStatus.SOLVED, "c"), store.get("1.3"));
        assertEquals(LessonStatus.IN_PROGRESS, progress.statusOf(LESSON_ONE));
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThrows(NullPointerException.class, () -> new LessonProgress(null));
        assertThrows(NullPointerException.class, () -> progress.statusOf(null));
        assertThrows(NullPointerException.class, () -> progress.solvedCount(null));
        assertThrows(NullPointerException.class, () -> progress.reset(null));
    }

    /**
     * A store whose writes for one exercise id fail, the way
     * JsonProgressStore fails when the file cannot be replaced.
     * Other calls pass through to the wrapped store.
     */
    private static final class FailingOnIdStore implements ProgressStore {
        private final ProgressStore delegate;
        private final String failingId;

        /**
         * @param delegate the store that receives every other call
         * @param failingId the exercise id whose save throws
         */
        FailingOnIdStore(ProgressStore delegate, String failingId) {
            this.delegate = delegate;
            this.failingId = failingId;
        }

        @Override
        public ExerciseProgress get(String exerciseId) {
            return delegate.get(exerciseId);
        }

        @Override
        public void save(String exerciseId, ExerciseStatus status, String lastPattern) {
            if (exerciseId.equals(failingId)) {
                throw new UncheckedIOException(new IOException("Simulated write failure"));
            }
            delegate.save(exerciseId, status, lastPattern);
        }
    }

    /**
     * Builds a lesson whose exercises have the given ids.
     *
     * @param id the lesson id
     * @param exerciseIds the exercise ids, in order
     * @return the lesson
     */
    private static Lesson lesson(String id, String... exerciseIds) {
        List<Exercise> exercises =
                List.of(exerciseIds).stream().map(LessonProgressTest::exercise).toList();
        return new Lesson(id, "Title " + id, "Explanation.", exercises);
    }

    /**
     * Builds a minimal valid exercise.
     *
     * @param id the exercise id
     * @return the exercise
     */
    private static Exercise exercise(String id) {
        TestString sample = new TestString("a", "Should be handled.");
        return new Exercise(
                id, "Exercise " + id, "Prompt.", MatchMode.FIND, List.of(sample), List.of(sample), null, "a", null);
    }
}
