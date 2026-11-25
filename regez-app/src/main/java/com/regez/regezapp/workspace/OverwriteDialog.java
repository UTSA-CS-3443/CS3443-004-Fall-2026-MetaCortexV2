/* *************************************************
 *  Purpose: Shared confirmation dialog shown before
 *           overwriting the Workspace's current state.
 ************************************************* */

package com.regez.regezapp.workspace;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.stage.Window;

/**
 * Confirmation dialogs that Welcome and Tutorial show before calling
 * loadPattern (when a pattern would be replaced) or loadExercise (when
 * the Workspace has unsaved work).
 */
public final class OverwriteDialog {

    private OverwriteDialog() {}

    /**
     * Show the overwrite confirmation dialog.
     *
     * @param owner the parent window for modality
     * @return true if the user confirmed, false if they cancelled
     */
    public static boolean confirmOverwrite(Window owner) {
        return confirm(
                owner,
                "Overwrite Workspace?",
                "This will overwrite and reset the Workspace.",
                "The current pattern and text in the Workspace will be replaced. This cannot be undone.");
    }

    /**
     * Show the confirmation Welcome "Edit" uses, which replaces only the
     * pattern and flags and keeps the text (WEL-4).
     *
     * @param owner the parent window for modality
     * @return true if the user confirmed, false if they cancelled
     */
    public static boolean confirmReplacePattern(Window owner) {
        return confirm(
                owner,
                "Replace pattern?",
                "This will replace the pattern in the Workspace.",
                "The current pattern and flags will be replaced. Your text stays.");
    }

    /**
     * Show a confirmation with "Overwrite" and "Cancel".
     *
     * @param owner the parent window for modality
     * @param title the window title
     * @param header the bold first line
     * @param content the explanation below it
     * @return true if the user chose "Overwrite"
     */
    private static boolean confirm(Window owner, String title, String header, String content) {
        ButtonType overwrite = new ButtonType("Overwrite");

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(header);
        alert.setContentText(content);
        alert.getButtonTypes().setAll(overwrite, ButtonType.CANCEL);

        return alert.showAndWait().filter(response -> response == overwrite).isPresent();
    }
}
