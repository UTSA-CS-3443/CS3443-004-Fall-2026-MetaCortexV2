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
    private final long timeoutMillis;

    /**
     * Constructs a Grader with the default 2 second timeout.
     *
     * @param matchService the match service for pattern compilation
     */
    public Grader(MatchService matchService) {
        this(matchService, TimeoutCharSequence.DEFAULT_TIMEOUT_MILLIS);
    }

    /**
     * Constructs a Grader with a custom timeout for each test
     * case match.
     *
     * @param matchService the match service for pattern compilation
     * @param timeoutMillis the time limit per test case in milliseconds
     */
    public Grader(MatchService matchService, long timeoutMillis) {
        if (matchService == null) {
            throw new IllegalArgumentException("Match service must not be null");
        }
        if (timeoutMillis <= 0) {
            throw new IllegalArgumentException("Timeout must be positive: " + timeoutMillis);
        }
        this.matchService = matchService;
        this.timeoutMillis = timeoutMillis;
    }

    /**
     * Grades a regex against the provided test cases.
     *
     * @param regex the regular expression to grade
     * @param flags the Java Pattern flags to apply
     * @param testCases the test cases to grade against
     * @param mode find (match anywhere) or full-match (entire string)
     * @return the grading result with per-case outcomes
     */
    public GradeResult grade(String regex, int flags, List<GradeTestCase> testCases, MatchMode mode) {
        if (testCases == null) {
            throw new IllegalArgumentException("Test cases must not be null");
        }
        if (mode == null) {
            throw new IllegalArgumentException("Match mode must not be null");
        }

        Pattern pattern;
        try {
            pattern = matchService.compilePattern(regex, flags);
        } catch (PatternSyntaxException e) {
            return buildNeutralResult(testCases, e.getDescription());
        } catch (IllegalArgumentException e) {
            return buildNeutralResult(testCases, e.getMessage());
        }

        List<GradeTestCaseResult> results = new ArrayList<>();

        for (GradeTestCase testCase : testCases) {
            MatchOutcome matched = runMatch(pattern, testCase.input(), mode);

            if (matched == MatchOutcome.TIMED_OUT) {
                results.add(new GradeTestCaseResult(testCase, TestCaseOutcome.NEUTRAL, MatchService.TIMEOUT_WARNING));
                continue;
            }

            if (matched == MatchOutcome.TOO_COMPLEX) {
                results.add(
                        new GradeTestCaseResult(testCase, TestCaseOutcome.NEUTRAL, MatchService.TOO_COMPLEX_WARNING));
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
    private MatchOutcome runMatch(Pattern pattern, String input, MatchMode mode) {
        try {
            CharSequence wrapped = new TimeoutCharSequence(input, timeoutMillis, new AtomicBoolean());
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
