package com.regez.core.model.grading;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class LessonStatusTest {

    @Test
    void emptyListReturnsNotStarted() {
        assertEquals(LessonStatus.NOT_STARTED, LessonStatus.derive(List.of()));
    }

    @Test
    void allNotStartedReturnsNotStarted() {
        assertEquals(
                LessonStatus.NOT_STARTED,
                LessonStatus.derive(List.of(ExerciseStatus.NOT_STARTED, ExerciseStatus.NOT_STARTED)));
    }

    @Test
    void oneInProgressReturnsInProgress() {
        assertEquals(
                LessonStatus.IN_PROGRESS,
                LessonStatus.derive(List.of(ExerciseStatus.IN_PROGRESS, ExerciseStatus.NOT_STARTED)));
    }

    @Test
    void oneSolvedNotAllReturnsInProgress() {
        assertEquals(
                LessonStatus.IN_PROGRESS,
                LessonStatus.derive(List.of(ExerciseStatus.SOLVED, ExerciseStatus.NOT_STARTED)));
    }

    @Test
    void allSolvedReturnsDone() {
        assertEquals(LessonStatus.DONE, LessonStatus.derive(List.of(ExerciseStatus.SOLVED, ExerciseStatus.SOLVED)));
    }

    @Test
    void mixedInProgressAndSolvedReturnsInProgress() {
        assertEquals(
                LessonStatus.IN_PROGRESS,
                LessonStatus.derive(
                        List.of(ExerciseStatus.SOLVED, ExerciseStatus.IN_PROGRESS, ExerciseStatus.NOT_STARTED)));
    }
}
