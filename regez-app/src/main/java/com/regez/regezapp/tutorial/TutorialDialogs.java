/* *************************************************
 *  Purpose: The Tutorial screen's Reset confirmation
 *           and Reset-failed dialogs, styled with the
 *           app theme instead of the JavaFX default
 *           (TUT-15).
 ************************************************* */

package com.regez.regezapp.tutorial;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.stage.Window;

/**
 * Dialogs open in their own window, which does not inherit the main
 * window's stylesheets, so each dialog copies them from its owner.
 */
final class TutorialDialogs {

    private static final String DIALOG_CLASS = "rz-dialog";
    private static final String PRIMARY_BUTTON_CLASS = "rz-dialog-primary";
    private static final String BUTTON_BAR_SELECTOR = ".button-bar";
    /** Cancel on the left and the action on the right, on every platform. */
    private static final String BUTTON_ORDER = "+CO";

    private TutorialDialogs() {}

    /**
     * Asks whether to reset a lesson. Cancel is the default button, so
     * pressing Enter does not clear progress by accident.
     *
     * @param owner the window the dialog belongs to
     * @param lessonTitle the title of the lesson to reset
     * @return true if the learner chose "Reset"
     */
    static boolean confirmReset(Window owner, String lessonTitle) {
        ButtonType reset = new ButtonType("Reset lesson", ButtonData.OK_DONE);
        Alert alert = themedAlert(
                owner,
                "Reset lesson?",
                "Reset “" + lessonTitle + "”?",
                "Its exercises go back to not started and their patterns are cleared. "
                        + "Other lessons keep their progress. This cannot be undone.");
        alert.getButtonTypes().setAll(ButtonType.CANCEL, reset);

        DialogPane pane = alert.getDialogPane();
        Button resetButton = (Button) pane.lookupButton(reset);
        resetButton.getStyleClass().add(PRIMARY_BUTTON_CLASS);
        resetButton.setDefaultButton(false);
        ((Button) pane.lookupButton(ButtonType.CANCEL)).setDefaultButton(true);

        return alert.showAndWait().filter(response -> response == reset).isPresent();
    }

    /**
     * Tells the learner a reset could not be saved.
     *
     * @param owner the window the dialog belongs to
     */
    static void showResetFailed(Window owner) {
        Alert alert = themedAlert(
                owner,
                "Reset failed",
                "The lesson could not be fully reset.",
                "Your progress could not be saved. Check that the RegEz storage folder can be read and written.");
        alert.getButtonTypes().setAll(ButtonType.OK);
        alert.showAndWait();
    }

    /**
     * Builds an alert with the app's stylesheets, no icon, and a fixed
     * button order.
     *
     * @param owner the window the dialog belongs to
     * @param title the window title
     * @param header the bold first line
     * @param content the explanation below it
     * @return the alert, not yet shown
     */
    private static Alert themedAlert(Window owner, String title, String header, String content) {
        Alert alert = new Alert(Alert.AlertType.NONE);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(header);
        alert.setContentText(content);
        alert.setGraphic(null);

        DialogPane pane = alert.getDialogPane();
        pane.getStyleClass().add(DIALOG_CLASS);
        copyStylesheets(owner, pane.getScene());
        Node buttonBar = pane.lookup(BUTTON_BAR_SELECTOR);
        if (buttonBar instanceof ButtonBar bar) {
            bar.setButtonOrder(BUTTON_ORDER);
        }
        return alert;
    }

    /**
     * Gives the dialog's window the same stylesheets as its owner, so the
     * theme's colors and fonts apply inside it.
     *
     * @param owner the owning window
     * @param dialogScene the dialog's scene
     */
    private static void copyStylesheets(Window owner, Scene dialogScene) {
        if (owner == null || owner.getScene() == null || dialogScene == null) {
            return;
        }
        dialogScene.getStylesheets().setAll(owner.getScene().getStylesheets());
    }
}
