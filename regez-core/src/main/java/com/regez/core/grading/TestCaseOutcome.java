package com.regez.core.grading;

/**
 * Purpose: Represents the outcome of grading a single test case.
 */
public enum TestCaseOutcome {

    /** The test string matched expectations. */
    PASS,

    /** The test string did not match expectations. */
    FAIL,

    /** Grading was not possible — the pattern is invalid or a match timed out. */
    NEUTRAL
}
