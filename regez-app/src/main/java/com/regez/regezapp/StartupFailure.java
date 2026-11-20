/* *************************************************
 *  Purpose: Turns an exception that stopped startup
 *           into the message shown to the user.
 ************************************************* */

package com.regez.regezapp;

/**
 * Describes why the app could not start. FXML loading wraps a failure in
 * several layers, so the useful message is on the innermost cause.
 */
final class StartupFailure {

    private StartupFailure() {}

    /**
     * Finds the innermost cause of an exception.
     *
     * @param error the exception that stopped startup
     * @return the deepest cause, or the exception itself if it has none
     */
    static Throwable rootCause(Throwable error) {
        Throwable current = error;
        // The identity check stops on an exception that lists itself as its cause.
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current;
    }

    /**
     * Builds the text for the startup error dialog from the root cause.
     *
     * @param error the exception that stopped startup
     * @return the root cause's message, or its type when it has no message
     */
    static String describe(Throwable error) {
        Throwable root = rootCause(error);
        String message = root.getMessage();
        if (message == null || message.isBlank()) {
            return root.getClass().getSimpleName();
        }
        return message;
    }
}
