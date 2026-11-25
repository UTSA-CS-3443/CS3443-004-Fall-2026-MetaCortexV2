/* *************************************************
 *  Purpose: An exercise's "Hint" and "Show solution"
 *           toggles and the panels they open, with
 *           "Use solution" (TUT-9, TUT-10).
 ************************************************* */

package com.regez.regezapp.tutorial;

import com.regez.core.content.Exercise;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * The help for one exercise. The hint and solution panels open
 * independently, so both can be open at once. An exercise without a hint
 * gets no "Hint" button, and a solution without a note shows only the
 * pattern.
 */
final class HelpPanels {

    private static final String TOGGLE_CLASS = "lesson-button";
    private static final String PANEL_CLASS = "exercise-help-panel";
    private static final String HINT_TEXT_CLASS = "exercise-hint-text";
    private static final String SOLUTION_ROW_CLASS = "exercise-solution-row";
    private static final String SOLUTION_PATTERN_CLASS = "exercise-solution-pattern";
    private static final String SOLUTION_NOTE_CLASS = "exercise-solution-note";
    private static final String HEADING_CLASS = "workspace-section-heading";
    private static final String MONO_CLASS = "mono";

    private final List<Node> buttons = new ArrayList<>();
    private final List<Node> panels = new ArrayList<>();

    /**
     * Builds the toggles and their panels, both closed.
     *
     * @param exercise the exercise whose hint and solution are shown
     * @param useSolution receives the solution pattern when the learner
     *     presses "Use solution"
     * @throws NullPointerException if either argument is null
     */
    HelpPanels(Exercise exercise, Consumer<String> useSolution) {
        Objects.requireNonNull(exercise, "exercise");
        Objects.requireNonNull(useSolution, "useSolution");
        if (exercise.hint() != null) {
            addToggle(hintPanel(exercise.hint()), HelpText::hintButtonLabel);
        }
        addToggle(solutionPanel(exercise, useSolution), HelpText::solutionButtonLabel);
    }

    /** @return the toggle buttons, for the exercise's button row */
    List<Node> buttons() {
        return List.copyOf(buttons);
    }

    /** @return the panels, hint first, for placing below the feedback line */
    List<Node> panels() {
        return List.copyOf(panels);
    }

    /**
     * Adds a button that opens and closes a panel, relabelling itself.
     *
     * @param panel the panel, which starts closed
     * @param label gives the button's label for whether the panel is open
     */
    private void addToggle(VBox panel, Function<Boolean, String> label) {
        Button toggle = new Button(label.apply(false));
        toggle.getStyleClass().add(TOGGLE_CLASS);
        setShown(panel, false);
        toggle.setOnAction(event -> {
            boolean isOpen = !panel.isVisible();
            setShown(panel, isOpen);
            toggle.setText(label.apply(isOpen));
        });
        buttons.add(toggle);
        panels.add(panel);
    }

    /**
     * Builds the hint panel. Its text wraps, so the panel grows to fit it.
     *
     * @param hint the hint text
     * @return the panel
     */
    private static VBox hintPanel(String hint) {
        Label text = styledLabel(hint, HINT_TEXT_CLASS);
        text.setWrapText(true);
        VBox panel = new VBox(text);
        panel.getStyleClass().add(PANEL_CLASS);
        return panel;
    }

    /**
     * Builds the solution panel: heading, the pattern with "Use solution",
     * and the one-line note when the exercise has one.
     *
     * @param exercise the exercise
     * @param useSolution receives the solution when the button is pressed
     * @return the panel
     */
    private static VBox solutionPanel(Exercise exercise, Consumer<String> useSolution) {
        Label pattern = styledLabel(exercise.solution(), SOLUTION_PATTERN_CLASS);
        pattern.getStyleClass().add(MONO_CLASS);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button use = new Button(HelpText.USE_SOLUTION_LABEL);
        use.getStyleClass().add(TOGGLE_CLASS);
        use.setOnAction(event -> useSolution.accept(exercise.solution()));
        HBox row = new HBox(pattern, spacer, use);
        row.getStyleClass().add(SOLUTION_ROW_CLASS);
        VBox panel = new VBox(styledLabel(HelpText.SOLUTION_HEADING, HEADING_CLASS), row);
        if (exercise.solutionNote() != null) {
            Label note = styledLabel(exercise.solutionNote(), SOLUTION_NOTE_CLASS);
            note.setWrapText(true);
            panel.getChildren().add(note);
        }
        panel.getStyleClass().add(PANEL_CLASS);
        return panel;
    }

    /**
     * Shows or hides a node, taking its space away while hidden.
     *
     * @param node the node
     * @param isShown true to show it
     */
    private static void setShown(Node node, boolean isShown) {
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
    private static Label styledLabel(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().add(styleClass);
        return label;
    }
}
