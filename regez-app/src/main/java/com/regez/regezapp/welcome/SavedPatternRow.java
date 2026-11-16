/* *************************************************
 *  Purpose: One row of the Welcome screen's saved
 *           patterns list: warning icon, name,
 *           pattern, "Edit", and "Delete" (WEL-3).
 ************************************************* */

package com.regez.regezapp.welcome;

import com.regez.core.storage.SavedPattern;
import java.util.Optional;
import java.util.function.Consumer;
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
final class SavedPatternRow extends HBox {

    private static final String WARNING_GLYPH = "!";
    private static final String WARNING_PREFIX = "This pattern has a syntax error: ";

    /**
     * Builds a row for one saved pattern.
     *
     * @param saved the saved pattern to show
     * @param onEdit called with the entry when "Edit" is pressed, or null
     *     to disable "Edit" until the Edit flow (H-2) is wired
     * @param onDelete called with the entry when "Delete" is pressed
     */
    SavedPatternRow(SavedPattern saved, Consumer<SavedPattern> onEdit, Consumer<SavedPattern> onDelete) {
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
     *
     * @param saved the saved pattern the icon belongs to
     * @return the icon label
     */
    private static Label warningIcon(SavedPattern saved) {
        Label icon = new Label(WARNING_GLYPH);
        icon.getStyleClass().add("saved-pattern-warning");
        Optional<String> error =
                saved.hasWarning() ? PatternWarning.describe(saved.getPattern(), saved.getFlags()) : Optional.empty();
        icon.setVisible(error.isPresent());
        error.ifPresent(message -> {
            icon.setTooltip(new Tooltip(WARNING_PREFIX + message));
            icon.setAccessibleText(WARNING_PREFIX + message);
        });
        return icon;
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
        label.setMinWidth(0);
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
