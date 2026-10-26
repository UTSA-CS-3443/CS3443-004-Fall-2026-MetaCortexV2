package com.regez.core.grading;

import com.regez.core.matching.MatchService;
import com.regez.core.matching.MatchTimeoutException;
import com.regez.core.matching.TimeoutCharSequence;
import java.util.ArrayList;
import java.util.List;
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
     * Constructs a Grader that delegates pattern compilation
     * and timeout behaviour to the given MatchService.
     *
     * @param matchService the match service to use
     */
    public Grader(MatchService matchService) {
        this.matchService = matchService;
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
        Pattern pattern;
        try {
            pattern = matchService.compilePattern(regex, flags);
        } catch (PatternSyntaxException e) {
            return buildNeutralResult(testCases, e.getDescription());
        }

        List<GradeTestCaseResult> results = new ArrayList<>();
        String firstFailure = null;

        for (GradeTestCase testCase : testCases) {
            boolean matched = runMatch(pattern, testCase.input(), mode);
            boolean pass = matched == testCase.expectedMatch();

            if (pass) {
                results.add(new GradeTestCaseResult(testCase, TestCaseOutcome.PASS, null));
            } else {
                String message = buildFailureMessage(testCase);
                if (firstFailure == null) {
                    firstFailure = message;
                }
                results.add(new GradeTestCaseResult(testCase, TestCaseOutcome.FAIL, message));
            }
        }

        return new GradeResult(List.copyOf(results), firstFailure, null);
    }

    @SuppressWarnings("java:S1181")
    private boolean runMatch(Pattern pattern, String input, MatchMode mode) {
        try {
            CharSequence wrapped = new TimeoutCharSequence(input);
            Matcher matcher = pattern.matcher(wrapped);
            return mode == MatchMode.FULL_MATCH ? matcher.matches() : matcher.find();
        } catch (MatchTimeoutException | StackOverflowError e) {
            return false;
        }
    }

    private static GradeResult buildNeutralResult(List<GradeTestCase> testCases, String error) {
        List<GradeTestCaseResult> results = testCases.stream()
                .map(tc -> new GradeTestCaseResult(tc, TestCaseOutcome.NEUTRAL, null))
                .toList();
        return new GradeResult(results, null, error);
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
