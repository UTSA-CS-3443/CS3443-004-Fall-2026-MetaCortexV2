/* *************************************************
 *  Purpose: Shared confirmation dialog shown before
 *           overwriting the Workspace's current state.
 ************************************************* */

package com.regez.regezapp.workspace;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.stage.Window;

/**
 * Confirmation dialog that Welcome and Tutorial show before calling
 * loadPattern or loadExercise when the Workspace has unsaved work.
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
        ButtonType overwrite = new ButtonType("Overwrite");

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(owner);
        alert.setTitle("Overwrite Workspace?");
        alert.setHeaderText("This will overwrite and reset the Workspace.");
        alert.setContentText("The current pattern and text in the Workspace will be replaced. This cannot be undone.");
        alert.getButtonTypes().setAll(overwrite, ButtonType.CANCEL);

        return alert.showAndWait().filter(response -> response == overwrite).isPresent();
    }
}
