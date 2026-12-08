package com.regez.core.model.grading;

/**
 * Purpose: Holds the grading outcome for a single test case.
 *
 * @param testCase the test case that was graded
 * @param outcome pass, fail, or neutral
 * @param message feedback text for this case: the failure message for
 *        FAIL, the timeout or complexity warning for a NEUTRAL case
 *        that was cut short, otherwise null
 */
public record GradeTestCaseResult(GradeTestCase testCase, TestCaseOutcome outcome, String message) {

    /**
     * Validates the result.
     *
     * @throws IllegalArgumentException if testCase or outcome is null,
     *         or a FAIL outcome has no message
     */
    public GradeTestCaseResult {
        if (testCase == null) {
            throw new IllegalArgumentException("Test case must not be null");
        }
        if (outcome == null) {
            throw new IllegalArgumentException("Outcome must not be null");
        }
        if (outcome == TestCaseOutcome.FAIL && message == null) {
            throw new IllegalArgumentException("FAIL outcome requires a message");
        }
    }
}
