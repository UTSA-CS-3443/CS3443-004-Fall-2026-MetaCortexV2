/* *************************************************
 *  Purpose: The Workspace's right-column Matches
 *           panel: a "7 total" header, a scrolling
 *           list with one row per match, a "1-3 of 7"
 *           range indicator, and the cap notice.
 ************************************************* */

package com.regez.regezapp.view;

import com.regez.core.model.matching.MatchList;
import com.regez.core.model.matching.MatchRow;
import com.regez.regezapp.controller.MatchRangeFormatter;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.css.PseudoClass;
import javafx.scene.control.IndexedCell;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Tooltip;
import javafx.scene.control.skin.VirtualFlow;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Lists the current matches (WS-30 to WS-33). The list scrolls in its own
 * panel with no pagination; below it is an empty slot reserved for the
 * Pattern explained stretch goal, so a long list never pushes it off
 * screen. Choosing a row, by mouse or keyboard, reports it through
 * setOnRowChosen; clicking the already selected row reports it again, so
 * the user can jump back to a match after scrolling away.
 */
public class MatchesPanel extends VBox {

    /** Height of a two-line row. Fixed, so the list never measures 10,000 rows. */
    static final double ROW_HEIGHT = 46;

    /** Widest a row's tooltip grows before its text wraps. */
    private static final double TOOLTIP_MAX_WIDTH = 480;

    private static final String NO_MATCHES = "No matches";
    private static final PseudoClass EMPTY_MATCH = PseudoClass.getPseudoClass("empty-match");

    private final Label total = new Label();
    private final Label capNotice = new Label();
    private final ListView<MatchRow> list = new ListView<>();
    private final Label range = new Label();
    private final StackPane explainedSlot = new StackPane();

    private MatchList matches = MatchList.empty();
    private Consumer<MatchRow> onRowChosen;

    /** Set while code changes the selection, so that is not reported as a user choice. */
    private boolean selectingFromCode;

    /** The list's VirtualFlow, found once the skin exists; null before that. */
    private VirtualFlow<?> flow;

    private boolean rangeUpdateQueued;

    /**
     * Build the panel from top to bottom: header with the total, cap
     * notice, list, range indicator, and the reserved explained slot.
     * Starts empty.
     */
    public MatchesPanel() {
        getStyleClass().add("matches-panel");

        Label heading = new Label("MATCHES");
        heading.getStyleClass().add("workspace-section-heading");
        total.getStyleClass().add("matches-total");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(heading, spacer, total);
        header.getStyleClass().add("matches-header");

        capNotice.getStyleClass().add("matches-cap-notice");
        capNotice.setWrapText(true);
        capNotice.setMaxWidth(Double.MAX_VALUE);

        list.getStyleClass().add("matches-list");
        list.setFixedCellSize(ROW_HEIGHT);
        list.setCellFactory(view -> new RowCell());
        Label placeholder = new Label(NO_MATCHES);
        placeholder.getStyleClass().add("screen-note");
        list.setPlaceholder(placeholder);
        VBox.setVgrow(list, Priority.ALWAYS);
        list.getSelectionModel().selectedIndexProperty().addListener((obs, old, val) -> {
            int index = val.intValue();
            if (!selectingFromCode && index >= 0) {
                choose(list.getItems().get(index));
            }
        });
        list.skinProperty().addListener((obs, old, val) -> findFlow());
        list.heightProperty().addListener((InvalidationListener) obs -> queueRangeUpdate());

        range.getStyleClass().add("matches-range");

        explainedSlot.getStyleClass().add("matches-explained-slot");
        explainedSlot.setManaged(false);

        getChildren().addAll(header, capNotice, list, range, explainedSlot);
        setMatches(MatchList.empty());
    }

    /**
     * Show a new set of matches, scrolled to the top with nothing selected.
     *
     * @param newMatches the rows and total
     * @throws IllegalArgumentException if newMatches is null
     */
    public void setMatches(MatchList newMatches) {
        if (newMatches == null) {
            throw new IllegalArgumentException("Matches must not be null");
        }
        matches = newMatches;

        selectingFromCode = true;
        try {
            list.getSelectionModel().clearSelection();
            list.getItems().setAll(newMatches.getRows());
        } finally {
            selectingFromCode = false;
        }
        list.scrollTo(0);

        boolean any = newMatches.getTotalCount() > 0;
        total.setText(any ? MatchRangeFormatter.total(newMatches.getTotalCount()) : "");
        setShown(total, any);

        String notice = MatchRangeFormatter.capNotice(newMatches);
        capNotice.setText(notice);
        setShown(capNotice, !notice.isEmpty());

        queueRangeUpdate();
    }

    /** Return to an empty list. */
    public void clear() {
        setMatches(MatchList.empty());
    }

    /** @return the matches being shown */
    public MatchList getMatches() {
        return matches;
    }

    /**
     * Select a row without reporting it as a user choice, for keeping the
     * list in step with the caret. Scrolls the row into view if needed.
     *
     * @param index row index, or -1 to clear the selection
     * @throws IllegalArgumentException if index is out of range
     */
    public void selectRow(int index) {
        if (index < -1 || index >= list.getItems().size()) {
            throw new IllegalArgumentException(
                    "Row " + index + " is out of range for " + list.getItems().size() + " rows");
        }
        selectingFromCode = true;
        try {
            if (index < 0) {
                list.getSelectionModel().clearSelection();
            } else {
                list.getSelectionModel().clearAndSelect(index);
            }
        } finally {
            selectingFromCode = false;
        }
        if (index >= 0 && !isRowVisible(index)) {
            list.scrollTo(index);
        }
    }

    /**
     * @param callback called on the FX thread when the user chooses a row,
     *                 or clicks the selected row again; null for none
     */
    public void setOnRowChosen(Consumer<MatchRow> callback) {
        onRowChosen = callback;
    }

    /**
     * @return the empty slot below the list, reserved for the Pattern
     *         explained stretch goal (WS-32); not laid out until something
     *         is added and it is set managed
     */
    public StackPane getExplainedSlot() {
        return explainedSlot;
    }

    /**
     * Report a row the user chose to the row-chosen callback, if one is set.
     *
     * @param row the chosen row
     */
    private void choose(MatchRow row) {
        if (onRowChosen != null) {
            onRowChosen.accept(row);
        }
    }

    /** Find the list's VirtualFlow, which reports scrolling, once its skin is built. */
    private void findFlow() {
        if (list.lookup(".virtual-flow") instanceof VirtualFlow<?> found && found != flow) {
            flow = found;
            flow.positionProperty().addListener((InvalidationListener) obs -> queueRangeUpdate());
            queueRangeUpdate();
        }
    }

    /**
     * Update the range indicator after the next layout, when the visible
     * cells are known. Several changes in one pulse cause one update.
     */
    private void queueRangeUpdate() {
        if (rangeUpdateQueued) {
            return;
        }
        rangeUpdateQueued = true;
        Platform.runLater(() -> {
            rangeUpdateQueued = false;
            updateRange();
        });
    }

    /**
     * Set the range indicator ("1-3 of 7") from the first and last visible
     * rows, or hide it when the list is empty or not laid out yet.
     */
    private void updateRange() {
        int rows = list.getItems().size();
        if (flow == null) {
            findFlow();
        }
        IndexedCell<?> first = flow == null ? null : flow.getFirstVisibleCell();
        IndexedCell<?> last = flow == null ? null : flow.getLastVisibleCell();
        String text = rows == 0 || first == null || last == null
                ? ""
                : MatchRangeFormatter.range(first.getIndex(), last.getIndex(), rows);
        range.setText(text);
        setShown(range, !text.isEmpty());
    }

    /**
     * @param index row index
     * @return true if the row is on screen; false if it is not, or if the
     *         list is not laid out yet
     */
    private boolean isRowVisible(int index) {
        if (flow == null) {
            return false;
        }
        IndexedCell<?> first = flow.getFirstVisibleCell();
        IndexedCell<?> last = flow.getLastVisibleCell();
        return first != null && last != null && index >= first.getIndex() && index <= last.getIndex();
    }

    /**
     * Show or hide a label, taking it out of the layout while hidden.
     *
     * @param label the label
     * @param shown true to show it
     */
    private static void setShown(Label label, boolean shown) {
        label.setVisible(shown);
        label.setManaged(shown);
    }

    /** Two-line row: the matched text in monospace, then its location. */
    private final class RowCell extends ListCell<MatchRow> {

        private final Label text = new Label();
        private final Label location = new Label();
        private final VBox lines = new VBox(text, location);
        private final Tooltip tooltip = new Tooltip();

        /** Whether this row was already selected when the mouse went down. */
        private boolean wasSelected;

        /**
         * Style the row's labels and tooltip, and report a click on a row
         * that was already selected, which the selection listener misses.
         */
        RowCell() {
            getStyleClass().add("match-row");
            // Rows fit the panel's width; long text ends in "..." instead
            // of giving the list a horizontal scroll bar.
            setPrefWidth(0);
            text.getStyleClass().addAll("match-row-text", "mono");
            location.getStyleClass().add("match-row-location");
            lines.getStyleClass().add("match-row-lines");
            tooltip.getStyleClass().add("match-row-tooltip");
            tooltip.setWrapText(true);
            tooltip.setMaxWidth(TOOLTIP_MAX_WIDTH);

            addEventFilter(MouseEvent.MOUSE_PRESSED, event -> wasSelected = isSelected());
            addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
                if (event.getButton() == MouseButton.PRIMARY && wasSelected && !isEmpty() && getItem() != null) {
                    choose(getItem());
                }
            });
        }

        @Override
        protected void updateItem(MatchRow row, boolean empty) {
            super.updateItem(row, empty);
            setText(null);
            if (empty || row == null) {
                setGraphic(null);
                setTooltip(null);
                pseudoClassStateChanged(EMPTY_MATCH, false);
                return;
            }
            text.setText(row.text());
            location.setText(row.location());
            tooltip.setText(row.tooltip());
            setTooltip(tooltip);
            setGraphic(lines);
            pseudoClassStateChanged(EMPTY_MATCH, row.isEmpty());
        }
    }
}
