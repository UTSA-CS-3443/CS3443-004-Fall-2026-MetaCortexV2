package com.regez.core.grading;

import java.util.List;

/**
 * Purpose: Holds the complete result of grading all test cases
 *          in an exercise.
 *
 * @param results per-test-case outcomes
 * @param patternError the syntax error description if the pattern is invalid, or null
 */
public record GradeResult(List<GradeTestCaseResult> results, String patternError) {

    public GradeResult {
        if (results == null) {
            throw new IllegalArgumentException("Results must not be null");
        }
        if (patternError != null) {
            boolean allNeutral = results.stream().allMatch(r -> r.outcome() == TestCaseOutcome.NEUTRAL);
            if (!allNeutral) {
                throw new IllegalArgumentException("All outcomes must be NEUTRAL when patternError is set");
            }
        }
        results = List.copyOf(results);
    }

    /**
     * Returns the total number of test cases.
     *
     * @return the test count
     */
    public int totalTests() {
        return results.size();
    }

    /**
     * Returns the number of test cases that passed.
     *
     * @return the pass count
     */
    public int passedTests() {
        return (int) results.stream()
                .filter(r -> r.outcome() == TestCaseOutcome.PASS)
                .count();
    }

    /**
     * Returns true when all test cases passed and the pattern is valid.
     * An empty test list returns false.
     *
     * @return true if every case passed
     */
    public boolean passed() {
        return patternError == null && !results.isEmpty() && passedTests() == totalTests();
    }

    /**
     * Returns the feedback message for the first failing test case,
     * or null if no test case failed.
     *
     * @return the first failure message, or null
     */
    public String firstFailureMessage() {
        return results.stream()
                .filter(r -> r.outcome() == TestCaseOutcome.FAIL)
                .map(GradeTestCaseResult::message)
                .findFirst()
                .orElse(null);
    }

    /**
     * Returns the most useful feedback message for this result.
     * The pattern error comes first, since nothing was graded when
     * it is set. Otherwise checks FAIL outcomes, then NEUTRAL
     * outcomes (e.g. timeout or complexity warnings).
     *
     * @return the first feedback message, or null if there is none
     */
    public String firstFeedbackMessage() {
        if (patternError != null) {
            return patternError;
        }
        String failure = firstFailureMessage();
        if (failure != null) {
            return failure;
        }
        return results.stream()
                .filter(r -> r.outcome() == TestCaseOutcome.NEUTRAL)
                .map(GradeTestCaseResult::message)
                .filter(m -> m != null)
                .findFirst()
                .orElse(null);
    }
}
