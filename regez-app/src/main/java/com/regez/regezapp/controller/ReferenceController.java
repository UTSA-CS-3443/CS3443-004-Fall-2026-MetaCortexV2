/* *************************************************
 *  Purpose: Controller for the Reference screen:
 *           loads the bundled token categories,
 *           lays them out in two columns, and
 *           filters them as the user searches
 *           (REF-1 to REF-4).
 ************************************************* */

package com.regez.regezapp.controller;

import com.regez.core.model.content.ContentLoadException;
import com.regez.core.model.content.JsonContentLoader;
import com.regez.core.model.content.ReferenceCategory;
import com.regez.core.model.content.ReferenceFilter;
import com.regez.regezapp.view.ReferenceCategoryCard;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Shows the Reference screen. Content is read once when the screen loads;
 * each change to the search box rebuilds the visible cards.
 */
public class ReferenceController {

    private static final Logger LOG = System.getLogger(ReferenceController.class.getName());
    private static final String UNAVAILABLE_MESSAGE = "The Reference guide could not be loaded because this copy of"
            + " RegEz has a content problem. The rest of the app still works. Please report this issue.";
    private static final String NO_MATCHES_FORMAT = "No tokens match “%s”";
    private static final int COLUMN_COUNT = 2;
    private static final double COLUMN_PERCENT = 100.0 / COLUMN_COUNT;

    @FXML
    private VBox root;

    @FXML
    private TextField searchField;

    @FXML
    private StackPane results;

    private List<ReferenceCategory> categories = List.of();
    private Consumer<String> onTokenChosen = token -> {};

    /** Held in a field so the same instance can be removed from a scene. */
    private final EventHandler<KeyEvent> escapeFilter = this::clearSearchOnEscape;

    /**
     * Connects token clicks to the shared Workspace, inserting before switching
     * screens so navigation cannot move the remembered pattern cursor first.
     *
     * @param workspace the Workspace to insert into
     * @param openWorkspace switches to the Workspace screen
     * @throws NullPointerException if either argument is null
     */
    public void setWorkspace(WorkspaceContract workspace, Runnable openWorkspace) {
        Objects.requireNonNull(workspace, "workspace");
        Objects.requireNonNull(openWorkspace, "openWorkspace");
        onTokenChosen = token -> {
            workspace.insertToken(token);
            openWorkspace.run();
        };
    }

    /**
     * Loads the reference content and wires up live search and Esc to
     * clear. If the content cannot be loaded or is empty, logs the problem,
     * disables the search box, and shows an unavailable message instead.
     */
    @FXML
    private void initialize() {
        try {
            categories = new JsonContentLoader().loadReferenceCategories();
        } catch (ContentLoadException e) {
            LOG.log(Level.ERROR, "Could not load reference content", e);
            showUnavailable();
            return;
        }
        if (categories.isEmpty()) {
            LOG.log(Level.ERROR, "Reference content has no categories");
            showUnavailable();
            return;
        }
        searchField.textProperty().addListener((observable, oldText, newText) -> showMatches(newText));
        root.sceneProperty().addListener((observable, oldScene, newScene) -> moveEscapeFilter(oldScene, newScene));
        showMatches(searchField.getText());
    }

    /**
     * Moves the Esc filter to the scene this screen is now shown in. The
     * filter sits on the scene, not on this screen, because right after the
     * Reference tab is clicked the tab button outside this screen has focus,
     * and key events then never pass through this screen. A filter (capture
     * phase) also runs before the focused search box can consume Esc.
     *
     * @param oldScene the scene the screen left, or null
     * @param newScene the scene the screen joined, or null when another
     *     screen replaced it
     */
    private void moveEscapeFilter(Scene oldScene, Scene newScene) {
        if (oldScene != null) {
            oldScene.removeEventFilter(KeyEvent.KEY_PRESSED, escapeFilter);
        }
        if (newScene != null) {
            newScene.addEventFilter(KeyEvent.KEY_PRESSED, escapeFilter);
        }
    }

    /**
     * Clears the search when Esc is pressed while this screen is shown
     * (REF-3).
     *
     * @param event the key press
     */
    private void clearSearchOnEscape(KeyEvent event) {
        if (!shouldClearSearch(event.getCode(), searchField.getText())) {
            return;
        }
        searchField.clear();
        event.consume();
    }

    /**
     * Decides whether a key press should clear the search. Package-private
     * for testing.
     *
     * @param code the key pressed
     * @param searchText the current search text
     * @return true for Esc with text to clear; false otherwise, so Esc on an
     *     empty search still reaches other handlers
     */
    static boolean shouldClearSearch(KeyCode code, String searchText) {
        return code == KeyCode.ESCAPE && searchText != null && !searchText.isEmpty();
    }

    /**
     * Shows the categories matching a query, or the empty state if none do.
     *
     * @param query the current search text
     */
    private void showMatches(String query) {
        List<ReferenceCategory> matches = ReferenceFilter.filter(categories, query);
        if (matches.isEmpty()) {
            showMessage(noMatchesMessage(query));
            return;
        }
        results.getChildren().setAll(buildGrid(matches));
    }

    /**
     * Lays out category cards in COLUMN_COUNT columns, filling each row left
     * to right, so the cards after a filtered-out category close the gap.
     *
     * @param matches the categories to show
     * @return the grid of cards
     */
    private GridPane buildGrid(List<ReferenceCategory> matches) {
        GridPane grid = new GridPane();
        grid.getStyleClass().add("reference-grid");
        for (int i = 0; i < COLUMN_COUNT; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(COLUMN_PERCENT);
            grid.getColumnConstraints().add(column);
        }
        for (int i = 0; i < matches.size(); i++) {
            grid.add(
                    new ReferenceCategoryCard(matches.get(i), token -> onTokenChosen.accept(token)),
                    i % COLUMN_COUNT,
                    i / COLUMN_COUNT);
        }
        return grid;
    }

    /** Disables the search box and shows the unavailable message. */
    private void showUnavailable() {
        searchField.setDisable(true);
        showMessage(UNAVAILABLE_MESSAGE);
    }

    /**
     * Replaces the cards with a single wrapping message label.
     *
     * @param message the text to show
     */
    private void showMessage(String message) {
        Label label = new Label(message);
        label.getStyleClass().add("reference-empty");
        label.setWrapText(true);
        results.getChildren().setAll(label);
    }

    /**
     * Builds the empty-state text naming the query (REF-3). Package-private
     * for testing.
     *
     * @param query the search text that matched nothing
     * @return the message, quoting the query without surrounding spaces
     * @throws NullPointerException if query is null
     */
    static String noMatchesMessage(String query) {
        return NO_MATCHES_FORMAT.formatted(query.strip());
    }
}
