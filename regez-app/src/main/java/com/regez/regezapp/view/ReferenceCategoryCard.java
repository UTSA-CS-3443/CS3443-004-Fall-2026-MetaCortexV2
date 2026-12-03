/* *************************************************
 *  Purpose: One card on the Reference screen: a
 *           category heading above rows of token
 *           and meaning (REF-2).
 ************************************************* */

package com.regez.regezapp.view;

import com.regez.core.model.content.ReferenceCategory;
import com.regez.core.model.content.ReferenceToken;
import java.util.Objects;
import java.util.function.Consumer;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Card listing one category's tokens with their meanings. */
public final class ReferenceCategoryCard extends VBox {

    /**
     * Minimum width in pixels of the token column, so short tokens line up
     * across cards. Longer tokens widen the column instead of being cut off.
     */
    private static final double TOKEN_COLUMN_MIN_WIDTH = 96;

    /**
     * Builds a card for one category.
     *
     * @param category the category and the tokens to list
     * @param insertToken receives the working token text when a token is chosen
     */
    public ReferenceCategoryCard(ReferenceCategory category, Consumer<String> insertToken) {
        Objects.requireNonNull(insertToken, "insertToken");
        getStyleClass().add("reference-category");

        Label heading = new Label(category.category());
        heading.getStyleClass().add("reference-category-heading");

        GridPane rows = new GridPane();
        rows.getStyleClass().add("reference-token-rows");
        rows.getColumnConstraints().addAll(tokenColumn(), meaningColumn());
        int rowIndex = 0;
        for (ReferenceToken token : category.tokens()) {
            rows.addRow(rowIndex++, tokenButton(token, insertToken), meaningLabel(token));
        }

        getChildren().addAll(heading, rows);
    }

    /**
     * Creates the column holding token text. Its preferred width follows
     * the widest token in the card.
     *
     * @return the column constraints
     */
    private static ColumnConstraints tokenColumn() {
        ColumnConstraints column = new ColumnConstraints();
        column.setMinWidth(TOKEN_COLUMN_MIN_WIDTH);
        return column;
    }

    /**
     * Creates the column holding meanings, which takes the remaining width.
     *
     * @return the column constraints
     */
    private static ColumnConstraints meaningColumn() {
        ColumnConstraints column = new ColumnConstraints();
        column.setHgrow(Priority.ALWAYS);
        // Lets the column shrink below its longest meaning so meanings wrap.
        column.setMinWidth(0);
        return column;
    }

    /**
     * Creates a keyboard-accessible token button. Placeholder tokens insert
     * their working example from the bundled content instead of their label.
     *
     * @param token the token to show
     * @param insertToken receives the text to insert in the Workspace
     * @return the button
     */
    private static Button tokenButton(ReferenceToken token, Consumer<String> insertToken) {
        String insertion = token.insert() != null ? token.insert() : token.token();
        Button button = new Button(token.token());
        button.getStyleClass().addAll("reference-token", "mono");
        button.setMinWidth(Region.USE_PREF_SIZE);
        String action = "Insert " + insertion + " in Workspace";
        button.setAccessibleText(action);
        button.setTooltip(new Tooltip(action));
        button.setOnAction(event -> insertToken.accept(insertion));
        // JavaFX buttons use Space on every platform, but suppress Enter on
        // macOS. Filter both Enter events so the native binding cannot also fire.
        button.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ENTER) {
                button.fire();
                event.consume();
            }
        });
        button.addEventFilter(KeyEvent.KEY_RELEASED, event -> {
            if (event.getCode() == KeyCode.ENTER) {
                event.consume();
            }
        });
        return button;
    }

    /**
     * Creates the wrapping label showing a token's meaning.
     *
     * @param token the token whose meaning to show
     * @return the label
     */
    private static Label meaningLabel(ReferenceToken token) {
        Label label = new Label(token.meaning());
        label.getStyleClass().add("reference-meaning");
        label.setWrapText(true);
        return label;
    }
}
