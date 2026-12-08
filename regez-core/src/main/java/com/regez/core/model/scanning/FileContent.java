/* *************************************************
 *  Purpose: The text of one scanned file for the
 *           Folder mode file view, or the reason it
 *           cannot be shown.
 ************************************************* */

package com.regez.core.model.scanning;

/**
 * Content of one file for the read-only view; exactly one field is non-null.
 *
 * @param text the file's text, or null if it cannot be shown
 * @param error why the file cannot be shown, or null if text is set
 */
public record FileContent(String text, String error) {

    /**
     * Checks that exactly one of text and error is set.
     *
     * @throws IllegalArgumentException if both or neither are null
     */
    public FileContent {
        if ((text == null) == (error == null)) {
            throw new IllegalArgumentException("Exactly one of text and error must be non-null");
        }
    }
}
