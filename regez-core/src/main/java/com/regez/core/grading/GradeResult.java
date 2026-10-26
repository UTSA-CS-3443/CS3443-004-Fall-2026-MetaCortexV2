package com.regez.core.grading;

import java.util.List;

/**
 * Purpose: Holds the complete result of grading all test cases
 *          in an exercise.
 *
 * @param results per-test-case outcomes
 * @param firstFailureMessage feedback for the first failing case, or null
 * @param patternError the syntax error description if the pattern is invalid, or null
 */
public record GradeResult(List<GradeTestCaseResult> results, String firstFailureMessage, String patternError) {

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
        return patternError == null
                && !results.isEmpty()
                && results.stream().allMatch(r -> r.outcome() == TestCaseOutcome.PASS);
    }
}
