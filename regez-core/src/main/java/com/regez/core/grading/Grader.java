package com.regez.core.grading;

import com.regez.core.matching.MatchService;
import com.regez.core.matching.MatchTimeoutException;
import com.regez.core.matching.TimeoutCharSequence;
import java.util.ArrayList;
import java.util.List;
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
     * all test cases. After the first timeout or stack overflow,
     * remaining cases are marked NEUTRAL.
     *
     * @param regex the regular expression to grade
     * @param flags the Java Pattern flags to apply
     * @param testCases the test cases to grade against
     * @param mode find (match anywhere) or full-match (entire string)
     * @param cancelFlag set to true to cancel grading from the UI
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

        long deadlineNanos =
                System.nanoTime() + java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(matchService.getTimeoutMillis());

        List<GradeTestCaseResult> results = new ArrayList<>();
        String earlyExitMessage = null;

        for (GradeTestCase testCase : testCases) {
            if (earlyExitMessage != null) {
                results.add(new GradeTestCaseResult(testCase, TestCaseOutcome.NEUTRAL, earlyExitMessage));
                continue;
            }

            long remainingNanos = deadlineNanos - System.nanoTime();
            if (remainingNanos <= 0) {
                earlyExitMessage = MatchService.TIMEOUT_WARNING;
                results.add(new GradeTestCaseResult(testCase, TestCaseOutcome.NEUTRAL, earlyExitMessage));
                continue;
            }

            MatchOutcome matched = runMatch(pattern, testCase.input(), mode, remainingNanos, cancelFlag);

            if (matched == MatchOutcome.TIMED_OUT) {
                earlyExitMessage = MatchService.TIMEOUT_WARNING;
                results.add(new GradeTestCaseResult(testCase, TestCaseOutcome.NEUTRAL, earlyExitMessage));
                continue;
            }

            if (matched == MatchOutcome.TOO_COMPLEX) {
                earlyExitMessage = MatchService.TOO_COMPLEX_WARNING;
                results.add(new GradeTestCaseResult(testCase, TestCaseOutcome.NEUTRAL, earlyExitMessage));
                continue;
            }

            boolean pass = (matched == MatchOutcome.MATCHED) == testCase.expectedMatch();

            if (pass) {
                results.add(new GradeTestCaseResult(testCase, TestCaseOutcome.PASS, null));
            } else {
                results.add(new GradeTestCaseResult(testCase, TestCaseOutcome.FAIL, buildFailureMessage(testCase)));
            }
        }

        return new GradeResult(results, null);
    }

    private enum MatchOutcome {
        MATCHED,
        NOT_MATCHED,
        TIMED_OUT,
        TOO_COMPLEX
    }

    @SuppressWarnings("java:S1181")
    private static MatchOutcome runMatch(
            Pattern pattern, String input, MatchMode mode, long timeoutNanos, AtomicBoolean cancelFlag) {
        try {
            long timeoutMillis = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(timeoutNanos);
            if (timeoutMillis <= 0) {
                timeoutMillis = 1;
            }
            CharSequence wrapped = new TimeoutCharSequence(input, timeoutMillis, cancelFlag);
            Matcher matcher = pattern.matcher(wrapped);
            boolean found = mode == MatchMode.FULL_MATCH ? matcher.matches() : matcher.find();
            return found ? MatchOutcome.MATCHED : MatchOutcome.NOT_MATCHED;
        } catch (MatchTimeoutException e) {
            return MatchOutcome.TIMED_OUT;
        } catch (StackOverflowError e) {
            return MatchOutcome.TOO_COMPLEX;
        }
    }

    private static GradeResult buildNeutralResult(List<GradeTestCase> testCases, String error) {
        List<GradeTestCaseResult> results = testCases.stream()
                .map(tc -> new GradeTestCaseResult(tc, TestCaseOutcome.NEUTRAL, null))
                .toList();
        return new GradeResult(results, error);
    }

    private static String buildFailureMessage(GradeTestCase testCase) {
        if (testCase.failureMessage() != null) {
            return testCase.failureMessage();
        }
        if (testCase.expectedMatch()) {
            return "'" + testCase.input() + "' should match but does not";
        }
        return "'" + testCase.input() + "' should not match but does";
    }
}
