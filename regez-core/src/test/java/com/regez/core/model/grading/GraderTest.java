package com.regez.core.model.grading;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.model.matching.MatchMode;
import com.regez.core.model.matching.MatchOutcome;
import com.regez.core.model.matching.MatchService;
import com.regez.core.model.testing.CatastrophicPattern;
import com.regez.core.model.testing.SmallStack;
import com.regez.core.model.testing.StackOverflowPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class GraderTest {

    private final Grader grader = new Grader(new MatchService());
    private final AtomicBoolean cancelFlag = new AtomicBoolean();

    // --- Find mode ---

    @Test
    void findModePassesWhenMatchAnywhere() {
        GradeResult result = grader.grade(
                "hello", 0, List.of(new GradeTestCase("say hello world", true)), MatchMode.FIND, cancelFlag);

        assertTrue(result.passed());
        assertEquals(TestCaseOutcome.PASS, result.results().get(0).outcome());
    }

    @Test
    void findModeFailsWhenNoMatch() {
        GradeResult result =
                grader.grade("hello", 0, List.of(new GradeTestCase("goodbye", true)), MatchMode.FIND, cancelFlag);

        assertFalse(result.passed());
        assertEquals(TestCaseOutcome.FAIL, result.results().get(0).outcome());
    }

    @Test
    void findModeShouldNotMatchPassesWhenNoMatch() {
        GradeResult result =
                grader.grade("hello", 0, List.of(new GradeTestCase("goodbye", false)), MatchMode.FIND, cancelFlag);

        assertTrue(result.passed());
        assertEquals(TestCaseOutcome.PASS, result.results().get(0).outcome());
    }

    @Test
    void findModeShouldNotMatchFailsWhenMatchFound() {
        GradeResult result =
                grader.grade("hello", 0, List.of(new GradeTestCase("hello world", false)), MatchMode.FIND, cancelFlag);

        assertFalse(result.passed());
        assertEquals(TestCaseOutcome.FAIL, result.results().get(0).outcome());
    }

    // --- Full-match mode ---

    @Test
    void fullMatchPassesOnExactMatch() {
        GradeResult result =
                grader.grade("hello", 0, List.of(new GradeTestCase("hello", true)), MatchMode.FULL_MATCH, cancelFlag);

        assertTrue(result.passed());
    }

    @Test
    void fullMatchFailsOnPartialMatch() {
        GradeResult result = grader.grade(
                "hello", 0, List.of(new GradeTestCase("hello world", true)), MatchMode.FULL_MATCH, cancelFlag);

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
                MatchMode.FIND,
                cancelFlag);

        assertFalse(result.passed());
        assertNotNull(result.patternError());
        assertNull(result.firstFailureMessage());
        assertEquals(2, result.totalTests());
        for (GradeTestCaseResult r : result.results()) {
            assertEquals(TestCaseOutcome.NEUTRAL, r.outcome());
        }
    }

    // --- Null and empty regex ---

    @Test
    void nullRegexReturnsAllNeutral() {
        GradeResult result = grader.grade(null, 0, List.of(new GradeTestCase("abc", true)), MatchMode.FIND, cancelFlag);

        assertFalse(result.passed());
        assertNull(result.patternError());
        assertEquals(TestCaseOutcome.NEUTRAL, result.results().get(0).outcome());
    }

    @Test
    void emptyRegexReturnsAllNeutral() {
        GradeResult result = grader.grade("", 0, List.of(new GradeTestCase("abc", true)), MatchMode.FIND, cancelFlag);

        assertFalse(result.passed());
        assertNull(result.patternError());
        assertEquals(TestCaseOutcome.NEUTRAL, result.results().get(0).outcome());
    }

    // --- First failure message ---

    @Test
    void firstFailureUsesCustomMessage() {
        GradeResult result = grader.grade(
                "abc", 0, List.of(new GradeTestCase("xyz", true, "Uppercase F failed.")), MatchMode.FIND, cancelFlag);

        assertEquals("Uppercase F failed.", result.firstFailureMessage());
    }

    @Test
    void firstFailureFallbackShouldMatch() {
        GradeResult result =
                grader.grade("abc", 0, List.of(new GradeTestCase("xyz", true)), MatchMode.FIND, cancelFlag);

        assertEquals("'xyz' should match but does not", result.firstFailureMessage());
    }

    @Test
    void firstFailureFallbackShouldNotMatch() {
        GradeResult result =
                grader.grade("abc", 0, List.of(new GradeTestCase("abc", false)), MatchMode.FIND, cancelFlag);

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
                MatchMode.FIND,
                cancelFlag);

        assertEquals("First custom", result.firstFailureMessage());
        assertEquals(2, result.totalTests() - result.passedTests());
    }

    @Test
    void noFailureMessageWhenAllPass() {
        GradeResult result =
                grader.grade("abc", 0, List.of(new GradeTestCase("abc", true)), MatchMode.FIND, cancelFlag);

        assertNull(result.firstFailureMessage());
    }

    // --- Empty test cases ---

    @Test
    void emptyTestCasesDoesNotPass() {
        GradeResult result = grader.grade("abc", 0, List.of(), MatchMode.FIND, cancelFlag);

        assertFalse(result.passed());
        assertEquals(0, result.totalTests());
        assertNull(result.firstFailureMessage());
    }

    // --- Timeout ---

    @Test
    void timeoutReturnsNeutralNotFail() {
        Grader shortTimeout = new Grader(new MatchService(100));

        GradeResult result = shortTimeout.grade(
                CatastrophicPattern.REGEX,
                0,
                List.of(new GradeTestCase(CatastrophicPattern.TEXT, true)),
                MatchMode.FIND,
                cancelFlag);

        assertEquals(TestCaseOutcome.NEUTRAL, result.results().get(0).outcome());
    }

    @Test
    void timeoutDoesNotAwardFalsePass() {
        Grader shortTimeout = new Grader(new MatchService(100));

        GradeResult result = shortTimeout.grade(
                CatastrophicPattern.REGEX,
                0,
                List.of(new GradeTestCase(CatastrophicPattern.TEXT, false)),
                MatchMode.FIND,
                cancelFlag);

        assertEquals(TestCaseOutcome.NEUTRAL, result.results().get(0).outcome());
        assertFalse(result.passed());
    }

    @Test
    void timeoutFeedbackUsesExactTimeoutWarning() {
        Grader shortTimeout = new Grader(new MatchService(100));

        GradeResult result = shortTimeout.grade(
                CatastrophicPattern.REGEX,
                0,
                List.of(new GradeTestCase(CatastrophicPattern.TEXT, true)),
                MatchMode.FIND,
                cancelFlag);

        assertEquals(MatchService.TIMEOUT_WARNING, result.results().get(0).message());
    }

    @Test
    void timeoutFirstFeedbackMessageReturnsWarning() {
        Grader shortTimeout = new Grader(new MatchService(100));

        GradeResult result = shortTimeout.grade(
                CatastrophicPattern.REGEX,
                0,
                List.of(new GradeTestCase(CatastrophicPattern.TEXT, true)),
                MatchMode.FIND,
                cancelFlag);

        assertNull(result.patternError());
        assertNull(result.firstFailureMessage());
        assertEquals(MatchService.TIMEOUT_WARNING, result.firstFeedbackMessage());
    }

    @Test
    void firstFeedbackMessagePrefersFailOverNeutral() {
        GradeResult result = grader.grade(
                "abc",
                0,
                List.of(new GradeTestCase("xyz", true, "Custom fail"), new GradeTestCase("abc", true)),
                MatchMode.FIND,
                cancelFlag);

        assertEquals("Custom fail", result.firstFeedbackMessage());
    }

    @Test
    void firstFeedbackMessageNullWhenAllPass() {
        GradeResult result =
                grader.grade("abc", 0, List.of(new GradeTestCase("abc", true)), MatchMode.FIND, cancelFlag);

        assertNull(result.firstFeedbackMessage());
    }

    // --- Stack overflow ---

    @Test
    void stackOverflowReturnsNeutralWithComplexityWarning() throws InterruptedException {
        GradeResult result = SmallStack.call(() -> grader.grade(
                StackOverflowPattern.REGEX,
                0,
                List.of(new GradeTestCase(StackOverflowPattern.TEXT, true)),
                MatchMode.FULL_MATCH,
                cancelFlag));

        assertEquals(GradeStatus.TOO_COMPLEX, result.status());
        assertEquals(TestCaseOutcome.NEUTRAL, result.results().get(0).outcome());
        assertEquals(MatchService.TOO_COMPLEX_WARNING, result.results().get(0).message());
        assertEquals(MatchService.TOO_COMPLEX_WARNING, result.firstFeedbackMessage());
    }

    // --- Stopping early and the shared deadline ---

    @Test
    void timeoutKeepsEarlierOutcomesAndSkipsLaterCases() {
        Grader shortTimeout = new Grader(new MatchService(100));
        long startNanos = System.nanoTime();

        GradeResult result = shortTimeout.grade(
                CatastrophicPattern.REGEX,
                0,
                List.of(
                        new GradeTestCase("aa", true),
                        new GradeTestCase(CatastrophicPattern.TEXT, true),
                        new GradeTestCase("aa", true)),
                MatchMode.FIND,
                cancelFlag);

        long elapsedMillis = (System.nanoTime() - startNanos) / 1_000_000;
        assertEquals(
                List.of(TestCaseOutcome.PASS, TestCaseOutcome.NEUTRAL, TestCaseOutcome.NEUTRAL),
                result.results().stream().map(GradeTestCaseResult::outcome).toList());
        assertEquals(MatchService.TIMEOUT_WARNING, result.results().get(2).message());
        assertEquals(GradeStatus.TIMED_OUT, result.status());
        assertTrue(elapsedMillis < 1_000, "took " + elapsedMillis + " ms");
    }

    @Test
    void laterCasesGetOnlyTheTimeLeftOfTheSharedDeadline() {
        SlowMatchService slowService = new SlowMatchService(1_000, 50);

        new Grader(slowService)
                .grade(
                        "abc",
                        0,
                        List.of(
                                new GradeTestCase("abc", true),
                                new GradeTestCase("abc", true),
                                new GradeTestCase("abc", true)),
                        MatchMode.FIND,
                        cancelFlag);

        // Each case takes 50 ms, so a per-case deadline would hand every case the full 1000 ms.
        List<Long> limits = slowService.timeLimitsGiven();
        assertEquals(3, limits.size());
        assertTrue(limits.get(1) <= 960, "second case was given " + limits.get(1) + " ms");
        assertTrue(limits.get(2) <= 920, "third case was given " + limits.get(2) + " ms");
    }

    @Test
    void casesAfterTheDeadlineAreNeutralWithoutBeingRun() {
        SlowMatchService slowService = new SlowMatchService(20, 60);

        GradeResult result = new Grader(slowService)
                .grade(
                        "abc",
                        0,
                        List.of(new GradeTestCase("abc", true), new GradeTestCase("abc", true)),
                        MatchMode.FIND,
                        cancelFlag);

        assertEquals(1, slowService.timeLimitsGiven().size());
        assertEquals(TestCaseOutcome.PASS, result.results().get(0).outcome());
        assertEquals(TestCaseOutcome.NEUTRAL, result.results().get(1).outcome());
        assertEquals(MatchService.TIMEOUT_WARNING, result.results().get(1).message());
        assertEquals(GradeStatus.TIMED_OUT, result.status());
    }

    // --- Cancellation ---

    @Test
    void cancelledGradeReturnsNeutralInsteadOfThrowing() {
        GradeResult result = grader.grade(
                "abc",
                0,
                List.of(new GradeTestCase("abc", true), new GradeTestCase("xyz", false)),
                MatchMode.FIND,
                new AtomicBoolean(true));

        assertEquals(2, result.totalTests());
        assertTrue(result.results().stream().allMatch(r -> r.outcome() == TestCaseOutcome.NEUTRAL));
        assertFalse(result.passed());
        assertNull(result.patternError());
        assertTrue(result.isCancelled());
        assertFalse(result.wasAttempted());
    }

    @Test
    void cancelledGradeIsDistinguishableFromAnEmptyPattern() {
        List<GradeTestCase> testCases = List.of(new GradeTestCase("abc", true));

        GradeResult cancelled = grader.grade("abc", 0, testCases, MatchMode.FIND, new AtomicBoolean(true));
        GradeResult empty = grader.grade("", 0, testCases, MatchMode.FIND, cancelFlag);

        assertEquals(GradeStatus.CANCELLED, cancelled.status());
        assertEquals(GradeStatus.EMPTY_PATTERN, empty.status());
        assertFalse(empty.isCancelled());
    }

    @Test
    void finishedGradeReportsCompletedStatus() {
        GradeResult result =
                grader.grade("abc", 0, List.of(new GradeTestCase("xyz", true)), MatchMode.FIND, cancelFlag);

        assertEquals(GradeStatus.COMPLETED, result.status());
        assertTrue(result.wasAttempted());
    }

    // --- Pattern error feedback ---

    @Test
    void firstFeedbackMessageReturnsPatternErrorForInvalidPattern() {
        GradeResult result =
                grader.grade("[invalid", 0, List.of(new GradeTestCase("abc", true)), MatchMode.FIND, cancelFlag);

        assertNotNull(result.patternError());
        assertEquals(GradeStatus.INVALID_PATTERN, result.status());
        assertEquals(result.patternError(), result.firstFeedbackMessage());
    }

    // --- Blank custom message ---

    @Test
    void blankFailureMessageFallsBackToGeneratedMessage() {
        GradeResult result =
                grader.grade("abc", 0, List.of(new GradeTestCase("xyz", true, "  ")), MatchMode.FIND, cancelFlag);

        assertEquals("'xyz' should match but does not", result.firstFailureMessage());
    }

    // --- Null checks ---

    @Test
    void gradeRejectsNullTestCases() {
        assertThrows(IllegalArgumentException.class, () -> grader.grade("abc", 0, null, MatchMode.FIND, cancelFlag));
    }

    @Test
    void gradeRejectsNullMode() {
        assertThrows(
                IllegalArgumentException.class,
                () -> grader.grade("abc", 0, List.of(new GradeTestCase("x", true)), null, cancelFlag));
    }

    @Test
    void gradeRejectsNullCancelFlag() {
        assertThrows(
                IllegalArgumentException.class,
                () -> grader.grade("abc", 0, List.of(new GradeTestCase("x", true)), MatchMode.FIND, null));
    }

    // --- Flags ---

    @Test
    void flagsAreApplied() {
        GradeResult result = grader.grade(
                "hello",
                Pattern.CASE_INSENSITIVE,
                List.of(new GradeTestCase("HELLO", true)),
                MatchMode.FIND,
                cancelFlag);

        assertTrue(result.passed());
    }

    /**
     * A match service that takes a fixed time over every string and
     * reports it as matched, recording the time limit it was given
     * each time. Lets the deadline tests control how long a case
     * takes without depending on how fast a real pattern runs.
     */
    private static final class SlowMatchService extends MatchService {

        private final long delayMillis;
        private final List<Long> timeLimitsGiven = new ArrayList<>();

        SlowMatchService(long timeoutMillis, long delayMillis) {
            super(timeoutMillis);
            this.delayMillis = delayMillis;
        }

        @Override
        public MatchOutcome testMatch(
                Pattern pattern, String input, MatchMode mode, long timeoutMillis, AtomicBoolean cancelFlag) {
            timeLimitsGiven.add(timeoutMillis);
            try {
                Thread.sleep(delayMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while simulating a slow match", e);
            }
            return MatchOutcome.MATCHED;
        }

        List<Long> timeLimitsGiven() {
            return List.copyOf(timeLimitsGiven);
        }
    }
}
