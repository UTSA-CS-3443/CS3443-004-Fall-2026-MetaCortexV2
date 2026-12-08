package com.regez.core.model.grading;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class ExerciseStatusTest {

    private static GradeResult allPassing() {
        return new GradeResult(
                List.of(new GradeTestCaseResult(new GradeTestCase("abc", true), TestCaseOutcome.PASS, null)),
                GradeStatus.COMPLETED,
                null);
    }

    private static GradeResult someFailing() {
        return new GradeResult(
                List.of(
                        new GradeTestCaseResult(new GradeTestCase("abc", true), TestCaseOutcome.PASS, null),
                        new GradeTestCaseResult(
                                new GradeTestCase("xyz", true),
                                TestCaseOutcome.FAIL,
                                "'xyz' should match but does not")),
                GradeStatus.COMPLETED,
                null);
    }

    private static GradeResult allNeutral(GradeStatus status, String patternError) {
        return new GradeResult(
                List.of(new GradeTestCaseResult(new GradeTestCase("abc", true), TestCaseOutcome.NEUTRAL, null)),
                status,
                patternError);
    }

    @Test
    void cancelledSubmitLeavesStatusAlone() {
        GradeResult cancelled = allNeutral(GradeStatus.CANCELLED, null);

        assertEquals(ExerciseStatus.NOT_STARTED, ExerciseStatus.derive(ExerciseStatus.NOT_STARTED, true, cancelled));
        assertEquals(ExerciseStatus.IN_PROGRESS, ExerciseStatus.derive(ExerciseStatus.IN_PROGRESS, true, cancelled));
    }

    @Test
    void submitWithNoPatternLeavesStatusAlone() {
        GradeResult empty = allNeutral(GradeStatus.EMPTY_PATTERN, null);

        assertEquals(ExerciseStatus.NOT_STARTED, ExerciseStatus.derive(ExerciseStatus.NOT_STARTED, true, empty));
    }

    @Test
    void submitThatCouldNotBeGradedStillCountsAsAnAttempt() {
        GradeResult invalid = allNeutral(GradeStatus.INVALID_PATTERN, "Unclosed character class");
        GradeResult timedOut = allNeutral(GradeStatus.TIMED_OUT, null);

        assertEquals(ExerciseStatus.IN_PROGRESS, ExerciseStatus.derive(ExerciseStatus.NOT_STARTED, true, invalid));
        assertEquals(ExerciseStatus.IN_PROGRESS, ExerciseStatus.derive(ExerciseStatus.NOT_STARTED, true, timedOut));
    }

    @Test
    void statusesCarryTheirTutorialLabels() {
        assertEquals("Not started", ExerciseStatus.NOT_STARTED.getLabel());
        assertEquals("In progress", ExerciseStatus.IN_PROGRESS.getLabel());
        assertEquals("Solved", ExerciseStatus.SOLVED.getLabel());
    }

    @Test
    void notStartedStaysOnNonSubmit() {
        assertEquals(
                ExerciseStatus.NOT_STARTED, ExerciseStatus.derive(ExerciseStatus.NOT_STARTED, false, allPassing()));
    }

    @Test
    void notStartedToInProgressOnSubmitWithFailures() {
        assertEquals(
                ExerciseStatus.IN_PROGRESS, ExerciseStatus.derive(ExerciseStatus.NOT_STARTED, true, someFailing()));
    }

    @Test
    void notStartedToSolvedOnSubmitAllPassing() {
        assertEquals(ExerciseStatus.SOLVED, ExerciseStatus.derive(ExerciseStatus.NOT_STARTED, true, allPassing()));
    }

    @Test
    void inProgressToSolvedOnSubmitAllPassing() {
        assertEquals(ExerciseStatus.SOLVED, ExerciseStatus.derive(ExerciseStatus.IN_PROGRESS, true, allPassing()));
    }

    @Test
    void inProgressStaysOnSubmitWithFailures() {
        assertEquals(
                ExerciseStatus.IN_PROGRESS, ExerciseStatus.derive(ExerciseStatus.IN_PROGRESS, true, someFailing()));
    }

    @Test
    void inProgressStaysOnNonSubmit() {
        assertEquals(
                ExerciseStatus.IN_PROGRESS, ExerciseStatus.derive(ExerciseStatus.IN_PROGRESS, false, allPassing()));
    }

    @Test
    void solvedStaysAfterNonSubmitEdit() {
        assertEquals(ExerciseStatus.SOLVED, ExerciseStatus.derive(ExerciseStatus.SOLVED, false, someFailing()));
    }

    @Test
    void solvedStaysOnSubmitWithFailures() {
        assertEquals(ExerciseStatus.SOLVED, ExerciseStatus.derive(ExerciseStatus.SOLVED, true, someFailing()));
    }

    @Test
    void solvedStaysOnSubmitAllPassing() {
        assertEquals(ExerciseStatus.SOLVED, ExerciseStatus.derive(ExerciseStatus.SOLVED, true, allPassing()));
    }
}
