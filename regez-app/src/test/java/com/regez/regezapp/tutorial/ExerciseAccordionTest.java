/* *************************************************
 *  Purpose: Tests which exercise a lesson opens on
 *           in the accordion (TUT-4).
 ************************************************* */

package com.regez.regezapp.tutorial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.regez.core.grading.ExerciseStatus;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExerciseAccordionTest {

    private static final ExerciseStatus SOLVED = ExerciseStatus.SOLVED;
    private static final ExerciseStatus IN_PROGRESS = ExerciseStatus.IN_PROGRESS;
    private static final ExerciseStatus NOT_STARTED = ExerciseStatus.NOT_STARTED;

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
}
