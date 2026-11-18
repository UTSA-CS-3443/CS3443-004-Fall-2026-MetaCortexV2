/* *************************************************
 *  Purpose: One card on the Reference screen: a
 *           category heading above rows of token
 *           and meaning (REF-2).
 ************************************************* */

package com.regez.regezapp.reference;

import com.regez.core.content.ReferenceCategory;
import com.regez.core.content.ReferenceToken;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Card listing one category's tokens with their meanings. */
final class ReferenceCategoryCard extends VBox {

    /**
     * Minimum width in pixels of the token column, so short tokens line up
     * across cards. Longer tokens widen the column instead of being cut off.
     */
    private static final double TOKEN_COLUMN_MIN_WIDTH = 96;

    /**
     * Builds a card for one category.
     *
     * @param category the category and the tokens to list
     */
    ReferenceCategoryCard(ReferenceCategory category) {
        getStyleClass().add("reference-category");

        Label heading = new Label(category.category());
        heading.getStyleClass().add("reference-category-heading");

        GridPane rows = new GridPane();
        rows.getStyleClass().add("reference-token-rows");
        rows.getColumnConstraints().addAll(tokenColumn(), meaningColumn());
        int rowIndex = 0;
        for (ReferenceToken token : category.tokens()) {
            rows.addRow(rowIndex++, tokenLabel(token), meaningLabel(token));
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
     * Creates the monospaced label showing a token. It never shrinks below
     * its text, so a token is never cut off with an ellipsis.
     *
     * @param token the token to show
     * @return the label
     */
    private static Label tokenLabel(ReferenceToken token) {
        Label label = new Label(token.token());
        label.getStyleClass().addAll("reference-token", "mono");
        label.setMinWidth(Region.USE_PREF_SIZE);
        return label;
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
