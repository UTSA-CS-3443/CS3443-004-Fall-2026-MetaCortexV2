/* *************************************************
 *  Purpose: Tests which exercise a lesson opens on
 *           in the accordion (TUT-4), and that coming
 *           back to a lesson during a Submit reuses the
 *           exercise's state, and which exercises a
 *           lesson's Reset stops.
 ************************************************* */

package com.regez.regezapp.view;

import static com.regez.regezapp.controller.ExerciseFixtures.HEX_DIGIT;
import static com.regez.regezapp.controller.ExerciseFixtures.LOWERCASE_ONLY_PATTERN;
import static com.regez.regezapp.controller.ExerciseFixtures.PASSING_PATTERN;
import static com.regez.regezapp.controller.ExerciseFixtures.grade;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.model.content.Exercise;
import com.regez.core.model.content.Lesson;
import com.regez.core.model.grading.ExerciseStatus;
import com.regez.core.model.matching.MatchMode;
import com.regez.core.model.storage.ExerciseProgress;
import com.regez.core.model.storage.InMemoryProgressStore;
import com.regez.core.model.storage.ProgressStore;
import com.regez.regezapp.controller.ExerciseFixtures;
import com.regez.regezapp.controller.ExerciseState;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExerciseAccordionTest {

    private static final ExerciseStatus SOLVED = ExerciseStatus.SOLVED;
    private static final ExerciseStatus IN_PROGRESS = ExerciseStatus.IN_PROGRESS;
    private static final ExerciseStatus NOT_STARTED = ExerciseStatus.NOT_STARTED;

    private final ProgressStore store = new InMemoryProgressStore();

    @Test
    void opensOnTheFirstUnsolvedExercise() {
        assertEquals(1, ExerciseAccordion.firstUnsolvedIndex(List.of(SOLVED, IN_PROGRESS, NOT_STARTED)));
    }

    @Test
    void opensOnTheFirstExerciseWhenNoneAreSolved() {
        assertEquals(0, ExerciseAccordion.firstUnsolvedIndex(List.of(NOT_STARTED, NOT_STARTED)));
    }

    @Test
    void opensOnTheLastExerciseWhenOnlyItIsUnsolved() {
        assertEquals(2, ExerciseAccordion.firstUnsolvedIndex(List.of(SOLVED, SOLVED, NOT_STARTED)));
    }

    @Test
    void opensOnTheFirstExerciseWhenAllAreSolved() {
        assertEquals(0, ExerciseAccordion.firstUnsolvedIndex(List.of(SOLVED, SOLVED)));
    }

    @Test
    void lessonWithoutExercisesIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> ExerciseAccordion.firstUnsolvedIndex(List.of()));
    }

    @Test
    void comingBackDuringSubmitReusesTheSubmittingState() {
        ExerciseState submitting = new ExerciseState(HEX_DIGIT, store);

        ExerciseState reopened = ExerciseAccordion.stateFor(HEX_DIGIT, List.of(submitting), store);

        assertSame(submitting, reopened);
    }

    @Test
    void exerciseWithNoSubmitRunningLoadsItsSavedState() {
        store.save(HEX_DIGIT.id(), IN_PROGRESS, LOWERCASE_ONLY_PATTERN);
        ExerciseState otherExercise = new ExerciseState(otherExercise(), store);

        ExerciseState loaded = ExerciseAccordion.stateFor(HEX_DIGIT, List.of(otherExercise), store);

        assertNotSame(otherExercise, loaded);
        assertEquals(IN_PROGRESS, loaded.status());
        assertEquals(LOWERCASE_ONLY_PATTERN, loaded.pattern());
    }

    @Test
    void submitFinishingAfterComingBackIsNotOverwrittenByAnEdit() {
        ExerciseState submitting = new ExerciseState(HEX_DIGIT, store);
        submitting.setPattern(PASSING_PATTERN);
        ExerciseState reopened = ExerciseAccordion.stateFor(HEX_DIGIT, List.of(submitting), store);

        submitting.submit(PASSING_PATTERN, grade(PASSING_PATTERN));
        reopened.setPattern(LOWERCASE_ONLY_PATTERN);
        reopened.savePattern();

        assertEquals(new ExerciseProgress(SOLVED, LOWERCASE_ONLY_PATTERN), store.get(HEX_DIGIT.id()));
    }

    @Test
    void exerciseOfTheResetLessonIsInIt() {
        assertTrue(ExerciseAccordion.isInLesson(HEX_DIGIT, lessonOf(otherExercise(), HEX_DIGIT)));
    }

    @Test
    void exerciseOfAnotherLessonIsNotInTheResetLesson() {
        assertFalse(ExerciseAccordion.isInLesson(HEX_DIGIT, lessonOf(otherExercise())));
    }

    @Test
    void checkingLessonMembershipWithoutALessonIsRejected() {
        assertThrows(NullPointerException.class, () -> ExerciseAccordion.isInLesson(HEX_DIGIT, null));
    }

    @Test
    void lookingUpStateWithoutAnExerciseIsRejected() {
        assertThrows(NullPointerException.class, () -> ExerciseAccordion.stateFor(null, List.of(), store));
    }

    /**
     * Builds a lesson holding the given exercises.
     *
     * @param exercises the lesson's exercises, in order
     * @return the lesson
     */
    private static Lesson lessonOf(Exercise... exercises) {
        return new Lesson("lesson-02", "Character classes", "Explanation.", List.of(exercises));
    }

    /** @return an exercise with a different id from {@link ExerciseFixtures#HEX_DIGIT} */
    private static Exercise otherExercise() {
        return new Exercise(
                "2.2",
                "Another exercise",
                "Match a.",
                MatchMode.FIND,
                HEX_DIGIT.shouldMatch(),
                HEX_DIGIT.shouldNotMatch(),
                null,
                PASSING_PATTERN,
                null);
    }
}
