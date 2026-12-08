package com.regez.core.model.grading;

/**
 * Purpose: Represents the outcome of grading a single test case.
 */
public enum TestCaseOutcome {

    /** The test string matched expectations. */
    PASS,

    /** The test string did not match expectations. */
    FAIL,

    /**
     * The case was not graded: the pattern was empty or invalid, the
     * match timed out or overflowed the regex engine's stack, grading
     * was cancelled, or an earlier case stopped the run.
     */
    NEUTRAL
}
