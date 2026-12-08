/* *************************************************
 *  Purpose: Holds a test string and its failure
 *           message for exercise grading.
 ************************************************* */
package com.regez.core.model.content;

/**
 * A single test string used in an exercise.
 *
 * @param string the text to test against; may be empty
 * @param failureMessage feedback shown when this case fails
 */
public record TestString(String string, String failureMessage) {

    /**
     * Validates the test string. An empty string is allowed, since it is a
     * meaningful regex input.
     *
     * @throws IllegalArgumentException if string is null, or failureMessage is null or blank
     */
    public TestString {
        if (string == null) {
            throw new IllegalArgumentException("Test string must not be null");
        }
        if (failureMessage == null || failureMessage.isBlank()) {
            throw new IllegalArgumentException("Failure message must not be null or blank");
        }
    }
}
