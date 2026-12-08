/* *************************************************
 *  Purpose: The "Save pattern" dialog: asks for a
 *           name, offers "Update" and "Save as new"
 *           when the Workspace is linked to a saved
 *           entry, and notes a syntax error (WS-50).
 ************************************************* */

package com.regez.regezapp.view;

import java.util.Optional;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/**
 * Builds and shows the save dialog. Returns the name to save under;
 * the caller handles any overwrite confirmation.
 */
public final class SavePatternDialog {

    /** Shown when the current pattern does not compile. */
    static final String SYNTAX_ERROR_NOTE =
            "This pattern has a syntax error. You can still save it and finish it later.";

    private static final double CONTENT_SPACING = 8;
    private static final double CONTENT_WIDTH = 360;

    private SavePatternDialog() {}

    /**
     * Shows the dialog and waits for a choice.
     *
     * @param owner the parent window for modality
     * @param linkedName the saved entry the Workspace was opened from, or
     *     null when it is not linked to one that still exists
     * @param hasSyntaxError true to show the syntax error note
     * @return the name to save under, or empty if cancelled. "Update"
     *     returns linkedName; "Save" and "Save as new" return the typed name.
     */
    public static Optional<String> show(Window owner, String linkedName, boolean hasSyntaxError) {
        boolean isLinked = linkedName != null;
        ButtonType update = new ButtonType("Update", ButtonData.OTHER);
        ButtonType saveNew = new ButtonType(isLinked ? "Save as new" : "Save", ButtonData.OK_DONE);

        TextField nameField = new TextField();
        nameField.setPromptText(isLinked ? "Name for the new copy" : "Pattern name");

        Dialog<String> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Save pattern");
        dialog.setHeaderText(isLinked ? "Save changes to “" + linkedName + "”?" : "Save this pattern");
        dialog.getDialogPane().setContent(buildContent(nameField, isLinked, hasSyntaxError));
        dialog.getDialogPane().getButtonTypes().setAll(saveNew, ButtonType.CANCEL);
        if (isLinked) {
            dialog.getDialogPane().getButtonTypes().add(0, update);
        }

        // A new name is required for "Save" / "Save as new"; "Update" needs none.
        Node saveNewButton = dialog.getDialogPane().lookupButton(saveNew);
        saveNewButton.disableProperty().bind(nameField.textProperty().map(String::isBlank));

        dialog.setResultConverter(choice -> {
            if (choice == update) {
                return linkedName;
            }
            if (choice == saveNew) {
                return nameField.getText().trim();
            }
            return null;
        });
        Platform.runLater(nameField::requestFocus);
        return dialog.showAndWait();
    }

    /**
     * Lays out the explanation, name field, and optional syntax error note.
     *
     * @param nameField the name input
     * @param isLinked true when "Update" is offered
     * @param hasSyntaxError true to include the syntax error note
     * @return the dialog's content node
     */
    private static Node buildContent(TextField nameField, boolean isLinked, boolean hasSyntaxError) {
        VBox content = new VBox(CONTENT_SPACING);
        content.setPrefWidth(CONTENT_WIDTH);
        if (isLinked) {
            Label explain = new Label("“Update” replaces the saved pattern. "
                    + "“Save as new” keeps it and saves a copy under the name below.");
            explain.setWrapText(true);
            content.getChildren().add(explain);
        }
        content.getChildren().addAll(new Label("Name"), nameField);
        if (hasSyntaxError) {
            Label note = new Label(SYNTAX_ERROR_NOTE);
            note.setWrapText(true);
            content.getChildren().add(note);
        }
        return content;
    }
}
