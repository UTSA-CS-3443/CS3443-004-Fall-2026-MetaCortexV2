package com.regez.core.model.grading;

import java.util.List;

/**
 * Purpose: Holds the complete result of grading all test cases
 *          in an exercise.
 *
 * @param results per-test-case outcomes
 * @param status how grading ended
 * @param patternError why the pattern could not be compiled (a syntax
 *        error description or an invalid-flags message) when status
 *        is INVALID_PATTERN, otherwise null
 */
public record GradeResult(List<GradeTestCaseResult> results, GradeStatus status, String patternError) {

    /**
     * Validates that the status, the pattern error, and the per-case
     * outcomes agree with each other.
     *
     * @throws IllegalArgumentException if results or status is null,
     *         if patternError is set for any status but INVALID_PATTERN
     *         or missing for it, or if a case has a non-NEUTRAL outcome
     *         when no case was run
     */
    public GradeResult {
        if (results == null) {
            throw new IllegalArgumentException("Results must not be null");
        }
        if (status == null) {
            throw new IllegalArgumentException("Status must not be null");
        }
        results = List.copyOf(results);
        boolean isInvalidPattern = status == GradeStatus.INVALID_PATTERN;
        if (isInvalidPattern != (patternError != null)) {
            throw new IllegalArgumentException("patternError must be set exactly when status is INVALID_PATTERN");
        }
        boolean wasNothingRun = isInvalidPattern || status == GradeStatus.EMPTY_PATTERN;
        boolean isAllNeutral = results.stream().allMatch(r -> r.outcome() == TestCaseOutcome.NEUTRAL);
        if (wasNothingRun && !isAllNeutral) {
            throw new IllegalArgumentException("All outcomes must be NEUTRAL when no case was run");
        }
    }

    /**
     * Tells whether the caller cancelled this grade before it finished.
     *
     * @return true if grading was cancelled
     */
    public boolean isCancelled() {
        return status == GradeStatus.CANCELLED;
    }

    /**
     * Tells whether this grade counts as an attempt at the exercise.
     * A cancelled grade and a grade with no pattern do not: neither
     * says anything about what the student tried.
     *
     * @return false if grading was cancelled or there was no pattern
     */
    public boolean wasAttempted() {
        return status != GradeStatus.CANCELLED && status != GradeStatus.EMPTY_PATTERN;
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
