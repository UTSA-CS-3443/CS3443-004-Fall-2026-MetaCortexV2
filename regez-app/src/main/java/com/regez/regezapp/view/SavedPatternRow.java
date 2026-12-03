/* *************************************************
 *  Purpose: One row of the Welcome screen's saved
 *           patterns list: warning icon, name,
 *           pattern, "Edit", and "Delete" (WEL-3).
 ************************************************* */

package com.regez.regezapp.view;

import com.regez.core.model.storage.SavedPattern;
import com.regez.regezapp.controller.PatternWarning;
import java.util.Optional;
import java.util.function.Consumer;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.text.Text;

/**
 * Row showing one saved pattern. The name and pattern truncate with an
 * ellipsis and show the full text in a tooltip only when truncated.
 */
public final class SavedPatternRow extends HBox {

    private static final String WARNING_GLYPH = "!";
    private static final String WARNING_PREFIX = "This pattern has a syntax error: ";
    /** Space in pixels between the icon and its keyboard-shown tooltip. */
    private static final double TOOLTIP_GAP = 4;

    /**
     * Builds a row for one saved pattern.
     *
     * @param saved the saved pattern to show
     * @param onEdit called with the entry when "Edit" is pressed, or null
     *     to disable "Edit" when no Workspace is available
     * @param onDelete called with the entry when "Delete" is pressed
     */
    public SavedPatternRow(SavedPattern saved, Consumer<SavedPattern> onEdit, Consumer<SavedPattern> onDelete) {
        getStyleClass().add("saved-pattern-row");
        setAlignment(Pos.CENTER_LEFT);

        Label name = truncatingLabel(saved.getName(), "saved-pattern-name");
        Label pattern = truncatingLabel(saved.getPattern(), "saved-pattern-text");
        pattern.getStyleClass().add("mono");
        HBox.setHgrow(pattern, Priority.ALWAYS);
        pattern.setMaxWidth(Double.MAX_VALUE);

        Button edit = rowButton("Edit", "Edit " + saved.getName());
        edit.setDisable(onEdit == null);
        if (onEdit != null) {
            edit.setOnAction(event -> onEdit.accept(saved));
        }
        Button delete = rowButton("Delete", "Delete " + saved.getName());
        delete.setOnAction(event -> onDelete.accept(saved));

        getChildren().add(warningIcon(saved));
        getChildren().addAll(name, pattern, edit, delete);
    }

    /**
     * Builds the warning icon. It is hidden when the pattern compiles but
     * keeps its space, so names line up whether or not a row has one.
     * When shown, it takes keyboard focus and shows its error while
     * focused, so keyboard users can read it too.
     *
     * @param saved the saved pattern the icon belongs to
     * @return the icon label
     */
    private static Label warningIcon(SavedPattern saved) {
        Label icon = new Label(WARNING_GLYPH);
        icon.getStyleClass().add("saved-pattern-warning");
        Optional<String> error = PatternWarning.describe(saved);
        icon.setVisible(error.isPresent());
        error.ifPresent(message -> {
            Tooltip tooltip = new Tooltip(WARNING_PREFIX + message);
            icon.setTooltip(tooltip);
            icon.setAccessibleText(WARNING_PREFIX + message);
            icon.setFocusTraversable(true);
            icon.focusedProperty().addListener((observable, wasFocused, isFocused) -> {
                showWhileFocused(icon, tooltip, isFocused);
            });
        });
        return icon;
    }

    /**
     * Shows the tooltip just below the icon when it gains focus and hides
     * it when focus leaves. JavaFX only shows tooltips on mouse hover.
     *
     * @param icon the warning icon
     * @param tooltip the icon's tooltip
     * @param isFocused whether the icon now has focus
     */
    private static void showWhileFocused(Label icon, Tooltip tooltip, boolean isFocused) {
        if (!isFocused) {
            tooltip.hide();
            return;
        }
        Bounds bounds = icon.localToScreen(icon.getBoundsInLocal());
        if (bounds == null) {
            return;
        }
        tooltip.show(icon, bounds.getMinX(), bounds.getMaxY() + TOOLTIP_GAP);
    }

    /**
     * Builds a label that ends in an ellipsis when it does not fit and
     * shows its full text in a tooltip only while truncated.
     *
     * @param text the text to show
     * @param styleClass the CSS class for the label
     * @return the label
     */
    private static Label truncatingLabel(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().add(styleClass);
        label.setTextOverrun(OverrunStyle.ELLIPSIS);
        Tooltip fullText = new Tooltip(text);
        label.widthProperty().addListener((observable, oldWidth, newWidth) -> {
            label.setTooltip(isTruncated(label) ? fullText : null);
        });
        return label;
    }

    /**
     * Checks whether a label's text is wider than the space it has.
     *
     * @param label the label to measure
     * @return true when the label shows an ellipsis
     */
    private static boolean isTruncated(Label label) {
        Text probe = new Text(label.getText());
        probe.setFont(label.getFont());
        double available = label.getWidth() - label.snappedLeftInset() - label.snappedRightInset();
        return probe.getLayoutBounds().getWidth() > available;
    }

    /**
     * Builds an "Edit" or "Delete" button whose screen-reader text names
     * the pattern, since every row has the same visible labels.
     *
     * @param text the visible label
     * @param accessibleText the text read by assistive technology
     * @return the button
     */
    private static Button rowButton(String text, String accessibleText) {
        Button button = new Button(text);
        button.getStyleClass().add("saved-pattern-button");
        button.setAccessibleText(accessibleText);
        button.setMinWidth(Button.USE_PREF_SIZE);
        return button;
    }
}
