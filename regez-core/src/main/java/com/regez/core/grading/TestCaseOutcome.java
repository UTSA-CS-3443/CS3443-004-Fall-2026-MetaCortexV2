package com.regez.core.grading;

/**
 * Purpose: Represents the outcome of grading a single test case.
 */
public enum TestCaseOutcome {

    /** The test string matched expectations. */
    PASS,

    /** The test string did not match expectations. */
    FAIL,

    /** The pattern is invalid; no grading was possible. */
    NEUTRAL
}
