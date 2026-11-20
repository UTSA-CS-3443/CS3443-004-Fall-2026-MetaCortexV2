/* *************************************************
 *  Purpose: Tests StartupFailure, which finds the
 *           message shown when the app cannot start.
 ************************************************* */

package com.regez.regezapp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.IOException;
import java.io.UncheckedIOException;
import org.junit.jupiter.api.Test;

class StartupFailureTest {

    /** The innermost cause is found through several wrappers, as FXML loading produces. */
    @Test
    void rootCauseUnwrapsNestedLoadFailures() {
        IllegalStateException cause = new IllegalStateException("Reference controller failed");
        Exception wrapped = new IOException(
                "shell.fxml",
                new UncheckedIOException("Could not load reference.fxml", new IOException("load", cause)));

        assertSame(cause, StartupFailure.rootCause(wrapped));
    }

    /** An exception with no cause is its own root cause. */
    @Test
    void rootCauseOfUnwrappedExceptionIsItself() {
        IllegalStateException error = new IllegalStateException("Could not load font Inter-Regular.ttf");

        assertSame(error, StartupFailure.rootCause(error));
    }

    /** The dialog text is the root cause's message. */
    @Test
    void describeUsesRootCauseMessage() {
        Exception wrapped = new IOException("outer", new IllegalStateException("Could not load font Inter-Bold.ttf"));

        assertEquals("Could not load font Inter-Bold.ttf", StartupFailure.describe(wrapped));
    }

    /** A root cause without a message is described by its type. */
    @Test
    void describeFallsBackToTypeWhenMessageMissing() {
        Exception wrapped = new IOException("outer", new NullPointerException());

        assertEquals("NullPointerException", StartupFailure.describe(wrapped));
    }
}
