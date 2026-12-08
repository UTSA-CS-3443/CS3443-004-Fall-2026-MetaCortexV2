package com.regez.core.model.grading;

import com.regez.core.model.matching.MatchMode;
import com.regez.core.model.matching.MatchOutcome;
import com.regez.core.model.matching.MatchService;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Purpose: Grades a regular expression against exercise test
 *          strings. Supports find and full-match modes, returns
 *          per-test-case outcomes with feedback messages, and
 *          handles invalid patterns as neutral results.
 */
public class Grader {

    private final MatchService matchService;

    /**
     * Constructs a Grader that compiles and runs patterns through the
     * given match service. The service's time limit becomes the
     * budget for one whole grade() call.
     *
     * @param matchService the match service that compiles the pattern,
     *                     tests each string, and sets the time budget
     * @throws IllegalArgumentException if matchService is null
     */
    public Grader(MatchService matchService) {
        if (matchService == null) {
            throw new IllegalArgumentException("Match service must not be null");
        }
        this.matchService = matchService;
    }

    /**
     * Grades a regex against the provided test cases. Uses the
     * timeout from the match service as a shared deadline across
     * all test cases. A null, empty, or invalid regex marks every
     * case NEUTRAL without running any. A timeout, stack overflow,
     * or cancellation marks the case it happened on and every case
     * after it NEUTRAL; cases already graded keep their outcome. The
     * result's status says which of these happened.
     *
     * @param regex the regular expression to grade
     * @param flags the Java Pattern flags to apply
     * @param testCases the test cases to grade against
     * @param mode find (match anywhere) or full-match (entire string)
     * @param cancelFlag set to true to cancel grading from the UI;
     *                   a cancelled grade returns NEUTRAL outcomes
     *                   rather than throwing
     * @return the grading result with per-case outcomes
     * @throws IllegalArgumentException if testCases, mode, or
     *         cancelFlag is null
     */
    public GradeResult grade(
            String regex, int flags, List<GradeTestCase> testCases, MatchMode mode, AtomicBoolean cancelFlag) {
        if (testCases == null) {
            throw new IllegalArgumentException("Test cases must not be null");
        }
        if (mode == null) {
            throw new IllegalArgumentException("Match mode must not be null");
        }
        if (cancelFlag == null) {
            throw new IllegalArgumentException("Cancel flag must not be null");
        }

        if (regex == null || regex.isEmpty()) {
            return buildNeutralResult(testCases, GradeStatus.EMPTY_PATTERN, null);
        }

        Pattern pattern;
        try {
            pattern = matchService.compilePattern(regex, flags);
        } catch (PatternSyntaxException e) {
            return buildNeutralResult(testCases, GradeStatus.INVALID_PATTERN, e.getDescription());
        } catch (IllegalArgumentException e) {
            return buildNeutralResult(testCases, GradeStatus.INVALID_PATTERN, e.getMessage());
        }

        long deadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(matchService.getTimeoutMillis());

        List<GradeTestCaseResult> results = new ArrayList<>();
        MatchOutcome stopReason = null;

        for (GradeTestCase testCase : testCases) {
            if (stopReason == null) {
                long remainingNanos = deadlineNanos - System.nanoTime();
                MatchOutcome outcome = runMatch(pattern, testCase.input(), mode, remainingNanos, cancelFlag);
                if (outcome.isConclusive()) {
                    results.add(buildMatchResult(testCase, outcome));
                    continue;
                }
                stopReason = outcome;
            }
            results.add(new GradeTestCaseResult(testCase, TestCaseOutcome.NEUTRAL, stopReason.warning()));
        }

        return new GradeResult(results, toGradeStatus(stopReason), null);
    }

    /**
     * Translates the outcome that stopped grading into a grade status.
     *
     * @param stopReason the outcome that cut grading short, or null
     *        if every case ran
     * @return the matching grade status
     */
    private static GradeStatus toGradeStatus(MatchOutcome stopReason) {
        if (stopReason == null) {
            return GradeStatus.COMPLETED;
        }
        return switch (stopReason) {
            case TIMED_OUT -> GradeStatus.TIMED_OUT;
            case TOO_COMPLEX -> GradeStatus.TOO_COMPLEX;
            case CANCELLED -> GradeStatus.CANCELLED;
            case MATCHED, NOT_MATCHED -> throw new IllegalArgumentException("Not a stop reason: " + stopReason);
        };
    }

    /**
     * Tests one string within the time left before the shared deadline.
     *
     * @param pattern the compiled pattern
     * @param input the test string
     * @param mode find or full-match
     * @param remainingNanos the time left before the shared deadline
     * @param cancelFlag set to true to cancel the match
     * @return how the match ended
     */
    private MatchOutcome runMatch(
            Pattern pattern, String input, MatchMode mode, long remainingNanos, AtomicBoolean cancelFlag) {
        if (remainingNanos <= 0) {
            return MatchOutcome.TIMED_OUT;
        }
        // Less than a millisecond left rounds down to zero, which the match service rejects.
        long timeoutMillis = Math.max(1, TimeUnit.NANOSECONDS.toMillis(remainingNanos));
        return matchService.testMatch(pattern, input, mode, timeoutMillis, cancelFlag);
    }

    /**
     * Builds the PASS or FAIL result for a match that ran to completion.
     *
     * @param testCase the test case that was run
     * @param outcome MATCHED or NOT_MATCHED
     * @return the graded result
     */
    private static GradeTestCaseResult buildMatchResult(GradeTestCase testCase, MatchOutcome outcome) {
        boolean isPass = (outcome == MatchOutcome.MATCHED) == testCase.expectedMatch();
        if (isPass) {
            return new GradeTestCaseResult(testCase, TestCaseOutcome.PASS, null);
        }
        return new GradeTestCaseResult(testCase, TestCaseOutcome.FAIL, buildFailureMessage(testCase));
    }

    /**
     * Builds a result where no case was graded.
     *
     * @param testCases the test cases to report as NEUTRAL
     * @param status why nothing was graded
     * @param error the pattern error to attach, or null
     * @return the all-neutral result
     */
    private static GradeResult buildNeutralResult(List<GradeTestCase> testCases, GradeStatus status, String error) {
        List<GradeTestCaseResult> results = testCases.stream()
                .map(tc -> new GradeTestCaseResult(tc, TestCaseOutcome.NEUTRAL, null))
                .toList();
        return new GradeResult(results, status, error);
    }

    /**
     * Picks the feedback for a failed case: the custom message when
     * one was written, otherwise a generated one.
     *
     * @param testCase the test case that failed
     * @return the failure message, never blank
     */
    private static String buildFailureMessage(GradeTestCase testCase) {
        String custom = testCase.failureMessage();
        if (custom != null && !custom.isBlank()) {
            return custom;
        }
        if (testCase.expectedMatch()) {
            return "'" + testCase.input() + "' should match but does not";
        }
        return "'" + testCase.input() + "' should not match but does";
    }
}
