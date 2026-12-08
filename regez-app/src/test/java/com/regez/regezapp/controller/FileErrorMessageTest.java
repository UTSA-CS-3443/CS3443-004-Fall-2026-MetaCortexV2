/* *************************************************
 *  Purpose: Tests the messages "Open file" shows
 *           when a file is rejected (WS-2).
 ************************************************* */

package com.regez.regezapp.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.model.io.FileReadErrorKind;
import org.junit.jupiter.api.Test;

class FileErrorMessageTest {

    /** Verify each rejection reason names the file and explains why. */
    @Test
    void messagesNameFileAndReason() {
        assertEquals(
                "“photo.png” looks like a binary file, so it cannot be opened as text.",
                WorkspaceController.fileErrorMessage("photo.png", FileReadErrorKind.BINARY));
        assertEquals(
                "“big.log” is larger than 2 MB, the most Text mode can open.",
                WorkspaceController.fileErrorMessage("big.log", FileReadErrorKind.OVER_SIZE_LIMIT));
        assertEquals(
                "“gone.txt” could not be found.",
                WorkspaceController.fileErrorMessage("gone.txt", FileReadErrorKind.NOT_FOUND));
        assertEquals(
                "“locked.txt” could not be read.",
                WorkspaceController.fileErrorMessage("locked.txt", FileReadErrorKind.IO_ERROR));
    }

    /** Verify every error kind has a message, so a new kind cannot slip through blank. */
    @Test
    void everyKindHasMessage() {
        for (FileReadErrorKind kind : FileReadErrorKind.values()) {
            assertTrue(WorkspaceController.fileErrorMessage("f", kind).startsWith("“f” "));
        }
    }
}
