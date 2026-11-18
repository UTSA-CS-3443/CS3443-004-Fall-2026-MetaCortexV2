/* *************************************************
 *  Purpose: Holds a test string and its failure
 *           message for exercise grading.
 ************************************************* */
package com.regez.core.content;

/**
 * A single test string used in an exercise.
 *
 * @param string the text to test against
 * @param failureMessage feedback shown when this case fails
 */
public record TestString(String string, String failureMessage) {

    public TestString {
        if (string == null) {
            throw new IllegalArgumentException("Test string must not be null");
        }
        if (failureMessage == null || failureMessage.isBlank()) {
            throw new IllegalArgumentException("Failure message must not be null or blank");
        }
    }
}
