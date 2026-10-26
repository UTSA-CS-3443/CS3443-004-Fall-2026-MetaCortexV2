package com.regez.core.grading;

/**
 * Purpose: Holds the grading outcome for a single test case.
 *
 * @param testCase the test case that was graded
 * @param outcome pass, fail, or neutral
 * @param message feedback text for this case, or null if passed
 */
public record GradeTestCaseResult(GradeTestCase testCase, TestCaseOutcome outcome, String message) {}
