/* *************************************************
 *  Purpose: Signals that content files could not
 *           be loaded or parsed.
 ************************************************* */
package com.regez.core.content;

/**
 * Thrown when a content resource cannot be loaded.
 */
public class ContentLoadException extends RuntimeException {

    /**
     * @param message description of the loading failure
     */
    public ContentLoadException(String message) {
        super(message);
    }

    /**
     * @param message description of the loading failure
     * @param cause the underlying exception
     */
    public ContentLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
