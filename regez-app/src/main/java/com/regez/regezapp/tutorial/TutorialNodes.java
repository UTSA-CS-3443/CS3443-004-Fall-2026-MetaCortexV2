/* *************************************************
 *  Purpose: Small node helpers shared by the Tutorial
 *           screen's exercise and help views.
 ************************************************* */

package com.regez.regezapp.tutorial;

import javafx.scene.Node;
import javafx.scene.control.Label;

/** Helpers for building and showing nodes in the Tutorial views. */
final class TutorialNodes {

    private TutorialNodes() {}

    /**
     * Shows or hides a node, taking its space away while hidden.
     *
     * @param node the node
     * @param isShown true to show it
     */
    static void setShown(Node node, boolean isShown) {
        node.setVisible(isShown);
        node.setManaged(isShown);
    }

    /**
     * Creates a label with one style class.
     *
     * @param text the label text
     * @param styleClass the style class
     * @return the label
     */
    static Label styledLabel(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().add(styleClass);
        return label;
    }
}
