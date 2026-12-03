/* *************************************************
 *  Purpose: Controller for the Welcome screen: the
 *           three navigation cards and the saved
 *           patterns list with edit and delete
 *           (WEL-1 to WEL-6).
 ************************************************* */

package com.regez.regezapp.welcome;

import com.regez.core.model.storage.PatternStore;
import com.regez.core.model.storage.SavedPattern;
import com.regez.regezapp.workspace.OverwriteDialog;
import com.regez.regezapp.workspace.WorkspaceContract;
import java.io.UncheckedIOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/**
 * Shows the Welcome screen. The shell supplies the pattern store and the
 * navigation actions, and calls {@link #refreshPatterns()} whenever the
 * screen is shown so a pattern saved in the Workspace appears at once.
 */
public class WelcomeController {

    private static final Logger LOG = System.getLogger(WelcomeController.class.getName());
    private static final String EMPTY_MESSAGE =
            "No saved patterns yet. Use “Save pattern” in the Workspace to keep one here.";
    private static final String UNAVAILABLE_MESSAGE =
            "Saved patterns could not be loaded. Check that the RegEz storage folder can be read and written.";
    private static final String DELETE_FAILED_MESSAGE = "The pattern could not be deleted. Please try again.";

    @FXML
    private VBox patternList;

    private PatternStore store;
    private Runnable openWorkspace = () -> {};
    private Runnable openTutorial = () -> {};
    private Runnable openReference = () -> {};
    private Consumer<SavedPattern> onEdit;

    /**
     * Provides the store the saved patterns list reads and deletes from,
     * then fills the list. The shell skips this call when the store could
     * not be opened.
     *
     * @param store the saved pattern store
     * @throws NullPointerException if store is null
     */
    public void setPatternStore(PatternStore store) {
        this.store = Objects.requireNonNull(store, "store");
        refreshPatterns();
    }

    /**
     * Sets the actions the three cards run.
     *
     * @param workspace opens the Workspace screen
     * @param tutorial opens the Tutorial screen
     * @param reference opens the Reference screen
     * @throws NullPointerException if any action is null
     */
    public void setNavigation(Runnable workspace, Runnable tutorial, Runnable reference) {
        this.openWorkspace = Objects.requireNonNull(workspace, "workspace");
        this.openTutorial = Objects.requireNonNull(tutorial, "tutorial");
        this.openReference = Objects.requireNonNull(reference, "reference");
    }

    /**
     * Provides the Workspace that "Edit" loads saved patterns into
     * (WEL-4). Until it is set, "Edit" is shown but disabled.
     *
     * @param workspace the Workspace contract
     * @throws NullPointerException if workspace is null
     */
    public void setWorkspace(WorkspaceContract workspace) {
        PatternEditFlow flow = new PatternEditFlow(
                workspace,
                () -> OverwriteDialog.confirmReplacePattern(
                        patternList.getScene().getWindow()),
                () -> openWorkspace.run());
        this.onEdit = flow::edit;
        refreshPatterns();
    }

    /**
     * Rebuilds the saved patterns list from the store. Shows a message
     * instead when there are no saved patterns, or when no store was set
     * because it could not be opened.
     */
    public void refreshPatterns() {
        if (store == null) {
            showMessage(UNAVAILABLE_MESSAGE);
            return;
        }
        List<SavedPattern> patterns = store.getAll();
        if (patterns.isEmpty()) {
            showMessage(EMPTY_MESSAGE);
            return;
        }
        patternList.getChildren().clear();
        for (SavedPattern saved : patterns) {
            patternList.getChildren().add(new SavedPatternRow(saved, onEdit, this::confirmAndDelete));
        }
    }

    /**
     * Replaces the list with a single line of text.
     *
     * @param message the text to show
     */
    private void showMessage(String message) {
        Label label = new Label(message);
        label.getStyleClass().add("saved-patterns-empty");
        patternList.getChildren().setAll(label);
    }

    /** Runs the Workspace card's action. */
    @FXML
    private void showWorkspace() {
        openWorkspace.run();
    }

    /** Runs the Tutorial card's action. */
    @FXML
    private void showTutorial() {
        openTutorial.run();
    }

    /** Runs the Reference card's action. */
    @FXML
    private void showReference() {
        openReference.run();
    }

    /**
     * Asks before deleting a saved pattern, then deletes it and refreshes
     * the list (WEL-5). A failed write leaves the entry in place and tells
     * the user.
     *
     * @param saved the entry to delete
     */
    private void confirmAndDelete(SavedPattern saved) {
        if (!confirmDelete(saved.getName())) {
            return;
        }
        try {
            store.delete(saved.getName());
        } catch (UncheckedIOException e) {
            LOG.log(Level.WARNING, "Could not delete saved pattern " + saved.getName(), e);
            showDeleteFailed();
        }
        refreshPatterns();
    }

    /**
     * Shows the delete confirmation dialog.
     *
     * @param name the saved pattern's name, shown in the dialog
     * @return true if the user chose "Delete"
     */
    private boolean confirmDelete(String name) {
        ButtonType delete = new ButtonType("Delete", ButtonBar.ButtonData.OK_DONE);
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(patternList.getScene().getWindow());
        alert.setTitle("Delete saved pattern?");
        alert.setHeaderText("Delete “" + name + "”?");
        alert.setContentText("This removes it from your saved patterns. This cannot be undone.");
        alert.getButtonTypes().setAll(delete, ButtonType.CANCEL);
        return alert.showAndWait().filter(response -> response == delete).isPresent();
    }

    /** Tells the user a delete could not be written to disk. */
    private void showDeleteFailed() {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(patternList.getScene().getWindow());
        alert.setTitle("Delete failed");
        alert.setHeaderText(null);
        alert.setContentText(DELETE_FAILED_MESSAGE);
        alert.showAndWait();
    }
}
