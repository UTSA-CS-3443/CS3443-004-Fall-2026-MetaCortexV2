package com.regez.core.grading;

import com.regez.core.matching.MatchService;
import com.regez.core.matching.MatchTimeoutException;
import com.regez.core.matching.TimeoutCharSequence;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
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
     * Constructs a Grader that uses the given match service for
     * pattern compilation and timeout configuration.
     *
     * @param matchService the match service for pattern compilation
     *                     and timeout settings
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
     * all test cases. After the first timeout, stack overflow, or
     * cancellation, remaining cases are marked NEUTRAL.
     *
     * @param regex the regular expression to grade
     * @param flags the Java Pattern flags to apply
     * @param testCases the test cases to grade against
     * @param mode find (match anywhere) or full-match (entire string)
     * @param cancelFlag set to true to cancel grading from the UI;
     *                   a cancelled grade returns NEUTRAL outcomes
     *                   rather than throwing
     * @return the grading result with per-case outcomes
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
            return buildNeutralResult(testCases, null);
        }

        Pattern pattern;
        try {
            pattern = matchService.compilePattern(regex, flags);
        } catch (PatternSyntaxException e) {
            return buildNeutralResult(testCases, e.getDescription());
        } catch (IllegalArgumentException e) {
            return buildNeutralResult(testCases, e.getMessage());
        }

        long deadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(matchService.getTimeoutMillis());

        List<GradeTestCaseResult> results = new ArrayList<>();
        MatchOutcome stopReason = null;

        for (GradeTestCase testCase : testCases) {
            if (stopReason == null) {
                long remainingNanos = deadlineNanos - System.nanoTime();
                MatchOutcome outcome = runMatch(pattern, testCase.input(), mode, remainingNanos, cancelFlag);
                if (!outcome.stopsGrading()) {
                    results.add(buildMatchResult(testCase, outcome));
                    continue;
                }
                stopReason = outcome;
            }
            results.add(new GradeTestCaseResult(testCase, TestCaseOutcome.NEUTRAL, stopReason.feedback()));
        }

        return new GradeResult(results, null);
    }

    /**
     * What happened when one test string was run against the pattern.
     * The last three stop grading: every remaining case is reported
     * NEUTRAL with the same feedback.
     */
    private enum MatchOutcome {
        MATCHED(null),
        NOT_MATCHED(null),
        TIMED_OUT(MatchService.TIMEOUT_WARNING),
        TOO_COMPLEX(MatchService.TOO_COMPLEX_WARNING),
        CANCELLED(null);

        private final String feedback;

        MatchOutcome(String feedback) {
            this.feedback = feedback;
        }

        /**
         * Returns the feedback shown for cases left ungraded by this
         * outcome.
         *
         * @return the warning text, or null when there is nothing to show
         */
        private String feedback() {
            return feedback;
        }

        /**
         * Tells whether this outcome ends grading early.
         *
         * @return true unless the match ran to completion
         */
        private boolean stopsGrading() {
            return this != MATCHED && this != NOT_MATCHED;
        }
    }

    /**
     * Runs the pattern against one test string within the time left.
     * Every way TimeoutCharSequence can abort a match is turned into
     * an outcome here so nothing escapes grade().
     *
     * @param pattern the compiled pattern
     * @param input the test string
     * @param mode find or full-match
     * @param remainingNanos the time left before the shared deadline
     * @param cancelFlag set to true to cancel the match
     * @return how the match ended
     */
    private static MatchOutcome runMatch(
            Pattern pattern, String input, MatchMode mode, long remainingNanos, AtomicBoolean cancelFlag) {
        if (cancelFlag.get()) {
            return MatchOutcome.CANCELLED;
        }
        if (remainingNanos <= 0) {
            return MatchOutcome.TIMED_OUT;
        }
        // Less than a millisecond left rounds down to zero, which TimeoutCharSequence rejects.
        long timeoutMillis = Math.max(1, TimeUnit.NANOSECONDS.toMillis(remainingNanos));
        try {
            Matcher matcher = pattern.matcher(new TimeoutCharSequence(input, timeoutMillis, cancelFlag));
            boolean found = mode == MatchMode.FULL_MATCH ? matcher.matches() : matcher.find();
            return found ? MatchOutcome.MATCHED : MatchOutcome.NOT_MATCHED;
        } catch (MatchTimeoutException e) {
            return MatchOutcome.TIMED_OUT;
        } catch (CancellationException e) {
            return MatchOutcome.CANCELLED;
        } catch (StackOverflowError e) {
            return MatchOutcome.TOO_COMPLEX;
        }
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
     * @param error the pattern error to attach, or null
     * @return the all-neutral result
     */
    private static GradeResult buildNeutralResult(List<GradeTestCase> testCases, String error) {
        List<GradeTestCaseResult> results = testCases.stream()
                .map(tc -> new GradeTestCaseResult(tc, TestCaseOutcome.NEUTRAL, null))
                .toList();
        return new GradeResult(results, error);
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
