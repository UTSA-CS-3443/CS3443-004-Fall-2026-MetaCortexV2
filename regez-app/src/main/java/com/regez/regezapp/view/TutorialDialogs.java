/* *************************************************
 *  Purpose: The Tutorial screen's Reset confirmation
 *           and Reset-failed dialogs, styled with the
 *           app theme instead of the JavaFX default
 *           (TUT-15).
 ************************************************* */

package com.regez.regezapp.view;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.Objects;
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
public final class TutorialDialogs {

    private static final Logger LOG = System.getLogger(TutorialDialogs.class.getName());
    private static final String DIALOG_CLASS = "rz-dialog";
    private static final String PRIMARY_BUTTON_CLASS = "rz-dialog-primary";
    private static final String BUTTON_BAR_SELECTOR = ".button-bar";
    /** Cancel on the left and the action on the right, on every platform. */
    private static final String BUTTON_ORDER = "+CO";

    private static final String RESET_BUTTON_LABEL = "Reset lesson";
    private static final String RESET_TITLE = "Reset lesson?";
    private static final String RESET_HEADER_FORMAT = "Reset \u201C%s\u201D?";
    private static final String RESET_CONTENT = "Its exercises go back to not started and their patterns are cleared. "
            + "Other lessons keep their progress. This cannot be undone.";
    private static final String RESET_FAILED_TITLE = "Reset failed";
    private static final String RESET_FAILED_HEADER = "The lesson could not be fully reset.";
    private static final String RESET_FAILED_CONTENT =
            "Some of its exercises may already be reset. Check that the RegEz storage folder "
                    + "can be read and written, then try Reset again.";

    private TutorialDialogs() {}

    /**
     * Asks whether to reset a lesson. Cancel is the default button, so
     * pressing Enter does not clear progress by accident.
     *
     * @param owner the window the dialog belongs to
     * @param lessonTitle the title of the lesson to reset
     * @return true if the learner chose the reset button
     * @throws NullPointerException if lessonTitle is null
     */
    public static boolean confirmReset(Window owner, String lessonTitle) {
        Objects.requireNonNull(lessonTitle, "lessonTitle");
        ButtonType reset = new ButtonType(RESET_BUTTON_LABEL, ButtonData.OK_DONE);
        Alert alert = themedAlert(owner, RESET_TITLE, String.format(RESET_HEADER_FORMAT, lessonTitle), RESET_CONTENT);
        alert.getButtonTypes().setAll(ButtonType.CANCEL, reset);

        DialogPane pane = alert.getDialogPane();
        Button resetButton = (Button) pane.lookupButton(reset);
        resetButton.getStyleClass().add(PRIMARY_BUTTON_CLASS);
        resetButton.setDefaultButton(false);
        ((Button) pane.lookupButton(ButtonType.CANCEL)).setDefaultButton(true);

        return alert.showAndWait().filter(response -> response == reset).isPresent();
    }

    /**
     * Tells the learner a reset could not be fully saved, and that some
     * exercises may already be cleared.
     *
     * @param owner the window the dialog belongs to
     */
    public static void showResetFailed(Window owner) {
        Alert alert = themedAlert(owner, RESET_FAILED_TITLE, RESET_FAILED_HEADER, RESET_FAILED_CONTENT);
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
        } else {
            LOG.log(Level.WARNING, "Dialog has no button bar, so its buttons keep the platform order");
        }
        return alert;
    }

    /**
     * Gives the dialog's window the same stylesheets as its owner, so the
     * theme's colors and fonts apply inside it. If either window has no
     * scene the dialog keeps the JavaFX default look, which is logged.
     *
     * @param owner the owning window
     * @param dialogScene the dialog's scene
     */
    private static void copyStylesheets(Window owner, Scene dialogScene) {
        if (owner == null || owner.getScene() == null || dialogScene == null) {
            LOG.log(Level.WARNING, "Dialog has no owner scene to copy the theme from");
            return;
        }
        dialogScene.getStylesheets().setAll(owner.getScene().getStylesheets());
    }
}
