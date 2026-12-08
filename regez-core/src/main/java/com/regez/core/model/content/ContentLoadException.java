/* *************************************************
 *  Purpose: Signals that bundled content could not
 *           be loaded or does not fit the schema.
 ************************************************* */
package com.regez.core.model.content;

/**
 * Thrown when a bundled content resource is missing, unreadable, malformed
 * JSON, or does not conform to the content schema. The message names the
 * file and, where known, the exercise or category.
 */
public final class ContentLoadException extends RuntimeException {

    /**
     * Creates an exception with no underlying cause.
     *
     * @param message description of the failure, naming the file
     */
    public ContentLoadException(String message) {
        super(message);
    }

    /**
     * Creates an exception that wraps the error that caused it.
     *
     * @param message description of the failure, naming the file
     * @param cause the underlying exception
     */
    public ContentLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
