/* *************************************************
 *  Purpose: Controller for the Reference screen:
 *           loads the bundled token categories,
 *           lays them out in two columns, and
 *           filters them as the user searches
 *           (REF-1 to REF-3).
 ************************************************* */

package com.regez.regezapp.reference;

import com.regez.core.content.ContentLoadException;
import com.regez.core.content.JsonContentLoader;
import com.regez.core.content.ReferenceCategory;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.List;
import javafx.fxml.FXML;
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
    private static final String UNAVAILABLE_MESSAGE = "Reference content could not be loaded. Try reinstalling RegEz.";
    private static final int COLUMN_COUNT = 2;
    private static final double COLUMN_PERCENT = 100.0 / COLUMN_COUNT;

    @FXML
    private VBox root;

    @FXML
    private TextField searchField;

    @FXML
    private StackPane results;

    private List<ReferenceCategory> categories = List.of();

    /** Loads the content, shows every category, and starts listening to the search box. */
    @FXML
    private void initialize() {
        try {
            categories = new JsonContentLoader().loadReferenceCategories();
        } catch (ContentLoadException e) {
            LOG.log(Level.ERROR, "Could not load reference content", e);
            searchField.setDisable(true);
            showMessage(UNAVAILABLE_MESSAGE);
            return;
        }
        searchField.textProperty().addListener((observable, oldText, newText) -> showMatches(newText));
        // A filter, not a handler: the focused text field would otherwise see Esc first.
        root.addEventFilter(KeyEvent.KEY_PRESSED, this::clearSearchOnEscape);
        showMatches(searchField.getText());
    }

    /**
     * Clears the search when Esc is pressed anywhere on the screen (REF-3).
     *
     * @param event the key press
     */
    private void clearSearchOnEscape(KeyEvent event) {
        if (event.getCode() != KeyCode.ESCAPE || searchField.getText().isEmpty()) {
            return;
        }
        searchField.clear();
        event.consume();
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
     * Lays out category cards two per row, filling left then right, so a
     * hidden category lets the ones after it move up.
     *
     * @param matches the categories to show
     * @return the grid of cards
     */
    private static GridPane buildGrid(List<ReferenceCategory> matches) {
        GridPane grid = new GridPane();
        grid.getStyleClass().add("reference-grid");
        for (int i = 0; i < COLUMN_COUNT; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(COLUMN_PERCENT);
            grid.getColumnConstraints().add(column);
        }
        for (int i = 0; i < matches.size(); i++) {
            grid.add(new ReferenceCategoryCard(matches.get(i)), i % COLUMN_COUNT, i / COLUMN_COUNT);
        }
        return grid;
    }

    /**
     * Replaces the cards with a single line of text.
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
     * Builds the empty-state text naming the query (REF-3).
     *
     * @param query the search text that matched nothing
     * @return the message, quoting the query without surrounding spaces
     */
    static String noMatchesMessage(String query) {
        return "No tokens match “" + query.strip() + "”";
    }
}
