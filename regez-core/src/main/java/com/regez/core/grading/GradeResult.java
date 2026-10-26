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

    /**
     * Validates and defensively copies the results list.
     */
    public GradeResult {
        if (results == null) {
            throw new IllegalArgumentException("Results must not be null");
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
     * or null if all cases passed or the pattern is invalid.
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
}
