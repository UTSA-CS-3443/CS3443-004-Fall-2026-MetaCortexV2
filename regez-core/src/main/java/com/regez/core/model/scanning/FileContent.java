/* *************************************************
 *  Purpose: The text of one scanned file for the
 *           Folder mode file view, or the reason it
 *           cannot be shown.
 ************************************************* */

package com.regez.core.model.scanning;

/** Content of one file for the read-only view; exactly one field is non-null. */
public record FileContent(String text, String error) {

    public FileContent {
        if ((text == null) == (error == null)) {
            throw new IllegalArgumentException("Exactly one of text and error must be non-null");
        }
    }
}
