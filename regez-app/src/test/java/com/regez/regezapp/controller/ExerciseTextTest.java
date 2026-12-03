/* *************************************************
 *  Purpose: Tests ExerciseText, which words an
 *           exercise's summary, outcomes, and feedback
 *           (TUT-4, TUT-6, TUT-8, TUT-12).
 ************************************************* */

package com.regez.regezapp.controller;

import static com.regez.regezapp.controller.ExerciseFixtures.HEX_DIGIT;
import static com.regez.regezapp.controller.ExerciseFixtures.INVALID_PATTERN;
import static com.regez.regezapp.controller.ExerciseFixtures.LOWERCASE_ONLY_PATTERN;
import static com.regez.regezapp.controller.ExerciseFixtures.PASSING_PATTERN;
import static com.regez.regezapp.controller.ExerciseFixtures.UPPERCASE_FAILURE;
import static com.regez.regezapp.controller.ExerciseFixtures.grade;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.model.grading.ExerciseStatus;
import com.regez.core.model.grading.GradeResult;
import com.regez.core.model.grading.GradeStatus;
import com.regez.core.model.grading.GradeTestCaseResult;
import com.regez.core.model.grading.TestCaseOutcome;
import com.regez.regezapp.controller.ExerciseText.Feedback;
import com.regez.regezapp.controller.ExerciseText.FeedbackKind;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExerciseTextTest {

    private static final int TOTAL = 4;

    @Test
    void passingSummaryCountsCases() {
        assertEquals("4 of 5 passing", ExerciseText.passingSummary(4, 5));
    }

    @Test
    void collapsedSummaryOfSolvedExerciseIsSolved() {
        assertEquals("Solved", ExerciseText.collapsedSummary(ExerciseStatus.SOLVED, grade("x"), TOTAL));
    }

    @Test
    void collapsedSummaryOfGradedPatternCountsPassing() {
        assertEquals(
                "3 of 4 passing",
                ExerciseText.collapsedSummary(ExerciseStatus.NOT_STARTED, grade(LOWERCASE_ONLY_PATTERN), TOTAL));
    }

    @Test
    void collapsedSummaryOfUntouchedExerciseIsNotStarted() {
        assertEquals("Not started", ExerciseText.collapsedSummary(ExerciseStatus.NOT_STARTED, null, TOTAL));
        assertEquals("Not started", ExerciseText.collapsedSummary(ExerciseStatus.NOT_STARTED, grade(""), TOTAL));
    }

    @Test
    void collapsedSummaryOfSubmittedExerciseWithoutPatternShowsNonePassing() {
        assertEquals("0 of 4 passing", ExerciseText.collapsedSummary(ExerciseStatus.IN_PROGRESS, null, TOTAL));
    }

    @Test
    void outcomeLabelsAreWordsNotJustColors() {
        assertEquals("Pass", ExerciseText.outcomeLabel(TestCaseOutcome.PASS));
        assertEquals("Fail", ExerciseText.outcomeLabel(TestCaseOutcome.FAIL));
        assertEquals("Not checked", ExerciseText.outcomeLabel(TestCaseOutcome.NEUTRAL));
    }

    @Test
    void emptyTestStringIsShownAsALabel() {
        assertEquals("(empty string)", ExerciseText.displayString(""));
        assertEquals("abc", ExerciseText.displayString("abc"));
    }

    @Test
    void feedbackExplainsFirstFailureWithItsOwnMessage() {
        Feedback feedback = ExerciseText.feedback(grade(LOWERCASE_ONLY_PATTERN), ExerciseStatus.NOT_STARTED);

        assertEquals(new Feedback(FeedbackKind.FAILURE, UPPERCASE_FAILURE), feedback);
    }

    @Test
    void feedbackForInvalidPatternIsTheSyntaxError() {
        Feedback feedback = ExerciseText.feedback(grade(INVALID_PATTERN), ExerciseStatus.NOT_STARTED);

        assertEquals(FeedbackKind.ERROR, feedback.kind());
        assertTrue(feedback.text().contains("character range"), feedback.text());
    }

    @Test
    void feedbackForAllPassingAsksForSubmitUntilSolved() {
        Feedback beforeSubmit = ExerciseText.feedback(grade(PASSING_PATTERN), ExerciseStatus.IN_PROGRESS);
        Feedback afterSubmit = ExerciseText.feedback(grade(PASSING_PATTERN), ExerciseStatus.SOLVED);

        assertEquals(FeedbackKind.SUCCESS, beforeSubmit.kind());
        assertEquals("Every case passes. Press Submit to mark it solved.", beforeSubmit.text());
        assertEquals("Solved. Every case passes.", afterSubmit.text());
    }

    @Test
    void stoppedPatternShowsTheWarningNotAnEarlierFailure() {
        Feedback feedback = ExerciseText.feedback(ExerciseFixtures.timedOut(), ExerciseStatus.NOT_STARTED);

        assertEquals(new Feedback(FeedbackKind.WARNING, ExerciseFixtures.STOPPED_WARNING), feedback);
    }

    @Test
    void stoppedPatternWithoutAWarningUsesAGeneralOne() {
        List<GradeTestCaseResult> unchecked = HEX_DIGIT.toGradeTestCases().stream()
                .map(testCase -> new GradeTestCaseResult(testCase, TestCaseOutcome.NEUTRAL, null))
                .toList();

        Feedback timedOut = ExerciseText.feedback(
                new GradeResult(unchecked, GradeStatus.TIMED_OUT, null), ExerciseStatus.NOT_STARTED);
        Feedback tooComplex = ExerciseText.feedback(
                new GradeResult(unchecked, GradeStatus.TOO_COMPLEX, null), ExerciseStatus.NOT_STARTED);

        assertEquals(FeedbackKind.WARNING, timedOut.kind());
        assertTrue(timedOut.text().contains("too long"), timedOut.text());
        assertTrue(tooComplex.text().contains("too complex"), tooComplex.text());
    }

    @Test
    void collapsedSummaryOfStoppedPatternCountsWhatPassed() {
        assertEquals(
                "1 of 4 passing",
                ExerciseText.collapsedSummary(ExerciseStatus.NOT_STARTED, ExerciseFixtures.timedOut(), TOTAL));
    }

    @Test
    void chipOutcomesFollowTheGradeInOrder() {
        assertEquals(
                List.of(TestCaseOutcome.PASS, TestCaseOutcome.PASS, TestCaseOutcome.FAIL, TestCaseOutcome.PASS),
                ExerciseText.chipOutcomes(grade(LOWERCASE_ONLY_PATTERN), TOTAL));
    }

    @Test
    void chipsAreNotCheckedForAnInvalidPattern() {
        assertEquals(
                List.of(
                        TestCaseOutcome.NEUTRAL,
                        TestCaseOutcome.NEUTRAL,
                        TestCaseOutcome.NEUTRAL,
                        TestCaseOutcome.NEUTRAL),
                ExerciseText.chipOutcomes(grade(INVALID_PATTERN), TOTAL));
    }

    @Test
    void chipsWithoutAGradeAreNotChecked() {
        assertEquals(List.of(TestCaseOutcome.NEUTRAL, TestCaseOutcome.NEUTRAL), ExerciseText.chipOutcomes(null, 2));
    }

    @Test
    void passingSummaryOutsideRangeIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> ExerciseText.passingSummary(-1, 3));
        assertThrows(IllegalArgumentException.class, () -> ExerciseText.passingSummary(4, 3));
    }

    @Test
    void feedbackTextMustMatchItsKind() {
        assertThrows(IllegalArgumentException.class, () -> new Feedback(FeedbackKind.ERROR, ""));
        assertThrows(IllegalArgumentException.class, () -> new Feedback(FeedbackKind.NONE, "text"));
    }

    @Test
    void feedbackIsEmptyBeforeGradingOrForEmptyPattern() {
        assertEquals(
                FeedbackKind.NONE,
                ExerciseText.feedback(null, ExerciseStatus.NOT_STARTED).kind());
        assertEquals(
                FeedbackKind.NONE,
                ExerciseText.feedback(grade(""), ExerciseStatus.NOT_STARTED).kind());
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThrows(NullPointerException.class, () -> ExerciseText.collapsedSummary(null, null, TOTAL));
        assertThrows(NullPointerException.class, () -> ExerciseText.outcomeLabel(null));
        assertThrows(NullPointerException.class, () -> ExerciseText.displayString(null));
        assertThrows(NullPointerException.class, () -> ExerciseText.feedback(null, null));
    }
}
