package com.regez.core.grading;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.matching.MatchService;
import com.regez.core.testing.CatastrophicPattern;
import java.util.List;
import org.junit.jupiter.api.Test;

class GraderTest {

    private final Grader grader = new Grader(new MatchService());

    // --- Find mode ---

    @Test
    void findModePassesWhenMatchAnywhere() {
        GradeResult result =
                grader.grade("hello", 0, List.of(new GradeTestCase("say hello world", true)), MatchMode.FIND);

        assertTrue(result.passed());
        assertEquals(TestCaseOutcome.PASS, result.results().get(0).outcome());
    }

    @Test
    void findModeFailsWhenNoMatch() {
        GradeResult result = grader.grade("hello", 0, List.of(new GradeTestCase("goodbye", true)), MatchMode.FIND);

        assertFalse(result.passed());
        assertEquals(TestCaseOutcome.FAIL, result.results().get(0).outcome());
    }

    @Test
    void findModeShouldNotMatchPassesWhenNoMatch() {
        GradeResult result = grader.grade("hello", 0, List.of(new GradeTestCase("goodbye", false)), MatchMode.FIND);

        assertTrue(result.passed());
        assertEquals(TestCaseOutcome.PASS, result.results().get(0).outcome());
    }

    @Test
    void findModeShouldNotMatchFailsWhenMatchFound() {
        GradeResult result = grader.grade("hello", 0, List.of(new GradeTestCase("hello world", false)), MatchMode.FIND);

        assertFalse(result.passed());
        assertEquals(TestCaseOutcome.FAIL, result.results().get(0).outcome());
    }

    // --- Full-match mode ---

    @Test
    void fullMatchPassesOnExactMatch() {
        GradeResult result = grader.grade("hello", 0, List.of(new GradeTestCase("hello", true)), MatchMode.FULL_MATCH);

        assertTrue(result.passed());
    }

    @Test
    void fullMatchFailsOnPartialMatch() {
        GradeResult result =
                grader.grade("hello", 0, List.of(new GradeTestCase("hello world", true)), MatchMode.FULL_MATCH);

        assertFalse(result.passed());
        assertEquals(TestCaseOutcome.FAIL, result.results().get(0).outcome());
    }

    // --- Invalid pattern ---

    @Test
    void invalidPatternReturnsNeutralOutcomes() {
        GradeResult result = grader.grade(
                "[invalid",
                0,
                List.of(new GradeTestCase("abc", true), new GradeTestCase("xyz", false)),
                MatchMode.FIND);

        assertFalse(result.passed());
        assertNotNull(result.patternError());
        assertNull(result.firstFailureMessage());
        assertEquals(2, result.totalTests());
        for (GradeTestCaseResult r : result.results()) {
            assertEquals(TestCaseOutcome.NEUTRAL, r.outcome());
        }
    }

    // --- First failure message ---

    @Test
    void firstFailureUsesCustomMessage() {
        GradeResult result =
                grader.grade("abc", 0, List.of(new GradeTestCase("xyz", true, "Uppercase F failed.")), MatchMode.FIND);

        assertEquals("Uppercase F failed.", result.firstFailureMessage());
    }

    @Test
    void firstFailureFallbackShouldMatch() {
        GradeResult result = grader.grade("abc", 0, List.of(new GradeTestCase("xyz", true)), MatchMode.FIND);

        assertEquals("'xyz' should match but does not", result.firstFailureMessage());
    }

    @Test
    void firstFailureFallbackShouldNotMatch() {
        GradeResult result = grader.grade("abc", 0, List.of(new GradeTestCase("abc", false)), MatchMode.FIND);

        assertEquals("'abc' should not match but does", result.firstFailureMessage());
    }

    @Test
    void firstFailureMessagePicksFirstAmongMultipleFailures() {
        GradeResult result = grader.grade(
                "abc",
                0,
                List.of(
                        new GradeTestCase("abc", true),
                        new GradeTestCase("xyz", true, "First custom"),
                        new GradeTestCase("123", true, "Second custom")),
                MatchMode.FIND);

        assertEquals("First custom", result.firstFailureMessage());
        assertEquals(2, result.totalTests() - result.passedTests());
    }

    @Test
    void noFailureMessageWhenAllPass() {
        GradeResult result = grader.grade("abc", 0, List.of(new GradeTestCase("abc", true)), MatchMode.FIND);

        assertNull(result.firstFailureMessage());
    }

    // --- Empty test cases ---

    @Test
    void emptyTestCasesDoesNotPass() {
        GradeResult result = grader.grade("abc", 0, List.of(), MatchMode.FIND);

        assertFalse(result.passed());
        assertEquals(0, result.totalTests());
        assertNull(result.firstFailureMessage());
    }

    // --- Timeout ---

    @Test
    void timeoutReturnsNeutralNotFail() {
        Grader shortTimeout = new Grader(new MatchService(), 100);

        GradeResult result = shortTimeout.grade(
                CatastrophicPattern.REGEX,
                0,
                List.of(new GradeTestCase(CatastrophicPattern.TEXT, true)),
                MatchMode.FIND);

        assertEquals(TestCaseOutcome.NEUTRAL, result.results().get(0).outcome());
    }

    @Test
    void timeoutDoesNotAwardFalsePass() {
        Grader shortTimeout = new Grader(new MatchService(), 100);

        GradeResult result = shortTimeout.grade(
                CatastrophicPattern.REGEX,
                0,
                List.of(new GradeTestCase(CatastrophicPattern.TEXT, false)),
                MatchMode.FIND);

        assertEquals(TestCaseOutcome.NEUTRAL, result.results().get(0).outcome());
        assertFalse(result.passed());
    }

    @Test
    void timeoutFeedbackUsesMatchServiceMessage() {
        Grader shortTimeout = new Grader(new MatchService(), 100);

        GradeResult result = shortTimeout.grade(
                CatastrophicPattern.REGEX,
                0,
                List.of(new GradeTestCase(CatastrophicPattern.TEXT, true)),
                MatchMode.FIND);

        String feedback = result.results().get(0).message();
        assertNotNull(feedback);
        assertTrue(
                feedback.equals(MatchService.TIMEOUT_WARNING) || feedback.equals(MatchService.TOO_COMPLEX_WARNING),
                "Feedback should use a MatchService warning constant");
    }

    // --- Null checks ---

    @Test
    void gradeRejectsNullTestCases() {
        assertThrows(IllegalArgumentException.class, () -> grader.grade("abc", 0, null, MatchMode.FIND));
    }

    @Test
    void gradeRejectsNullMode() {
        assertThrows(
                IllegalArgumentException.class,
                () -> grader.grade("abc", 0, List.of(new GradeTestCase("x", true)), null));
    }

    // --- Flags ---

    @Test
    void flagsAreApplied() {
        GradeResult result = grader.grade(
                "hello",
                java.util.regex.Pattern.CASE_INSENSITIVE,
                List.of(new GradeTestCase("HELLO", true)),
                MatchMode.FIND);

        assertTrue(result.passed());
    }
}
