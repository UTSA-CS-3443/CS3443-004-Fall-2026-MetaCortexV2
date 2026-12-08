package com.regez.core.model.grading;

/**
 * Purpose: Holds one test string and its expected match result
 *          for exercise grading.
 *
 * @param input the test string
 * @param expectedMatch true if the pattern should match this string
 * @param failureMessage custom feedback when this case fails, or null for the default
 */
public record GradeTestCase(String input, boolean expectedMatch, String failureMessage) {

    /**
     * Validates that input is not null.
     */
    public GradeTestCase {
        if (input == null) {
            throw new IllegalArgumentException("Input must not be null");
        }
    }

    /**
     * Creates a test case with no custom failure message.
     *
     * @param input the test string
     * @param expectedMatch true if the pattern should match this string
     */
    public GradeTestCase(String input, boolean expectedMatch) {
        this(input, expectedMatch, null);
    }
}
