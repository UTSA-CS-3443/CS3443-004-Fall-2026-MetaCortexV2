/* *************************************************
 *  Purpose: An exercise's "Hint" and "Show solution"
 *           toggles and the panels they open, with
 *           "Use solution" (TUT-9, TUT-10).
 ************************************************* */

package com.regez.regezapp.view;

import static com.regez.regezapp.view.TutorialNodes.setShown;
import static com.regez.regezapp.view.TutorialNodes.styledLabel;

import com.regez.core.model.content.Exercise;
import com.regez.regezapp.controller.HelpText;
import com.regez.regezapp.controller.HelpToggles;
import com.regez.regezapp.controller.HelpToggles.Panel;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * The view of one exercise's {@link HelpToggles}. Pressing a toggle
 * flips its state there and then redraws the button and panel from it,
 * so the label always matches the panel.
 */
final class HelpPanels {

    private static final String SECONDARY_BUTTON_CLASS = "lesson-button";
    private static final String PANEL_CLASS = "exercise-help-panel";
    private static final String HINT_TEXT_CLASS = "exercise-hint-text";
    private static final String SOLUTION_ROW_CLASS = "exercise-solution-row";
    private static final String SOLUTION_PATTERN_CLASS = "exercise-solution-pattern";
    private static final String SOLUTION_NOTE_CLASS = "exercise-solution-note";
    private static final String HEADING_CLASS = "workspace-section-heading";
    private static final String MONO_CLASS = "mono";
    private static final String OPEN_SUFFIX = ", open";
    private static final String CLOSED_SUFFIX = ", closed";

    private final HelpToggles toggles;
    private final List<Node> buttons;
    private final List<Node> panels;

    /**
     * Builds a toggle and a closed panel for each help panel the exercise
     * has: the hint, if it has one, and always the solution.
     *
     * @param exercise the exercise whose hint and solution are shown
     * @param useSolution receives the solution pattern when the learner
     *     presses "Use solution"
     * @throws NullPointerException if either argument is null
     */
    HelpPanels(Exercise exercise, Consumer<String> useSolution) {
        Objects.requireNonNull(exercise, "exercise");
        Objects.requireNonNull(useSolution, "useSolution");
        toggles = new HelpToggles(exercise.hint() != null);
        List<Node> newButtons = new ArrayList<>();
        List<Node> newPanels = new ArrayList<>();
        for (Panel panel : toggles.panels()) {
            VBox content = panel == Panel.HINT ? hintPanel(exercise.hint()) : solutionPanel(exercise, useSolution);
            newButtons.add(toggleFor(panel, content));
            newPanels.add(content);
        }
        buttons = List.copyOf(newButtons);
        panels = List.copyOf(newPanels);
    }

    /** @return the toggle buttons, hint first, for the exercise's button row */
    List<Node> buttons() {
        return buttons;
    }

    /** @return the panels, hint first, for placing below the feedback line */
    List<Node> panels() {
        return panels;
    }

    /**
     * Builds the button that opens and closes a panel.
     *
     * @param panel which panel it controls
     * @param content the panel's node
     * @return the button
     */
    private Button toggleFor(Panel panel, VBox content) {
        Button toggle = new Button();
        toggle.getStyleClass().add(SECONDARY_BUTTON_CLASS);
        toggle.setOnAction(event -> {
            toggles.toggle(panel);
            show(panel, toggle, content);
        });
        show(panel, toggle, content);
        return toggle;
    }

    /**
     * Draws a toggle and its panel from the panel's state, telling screen
     * readers whether it is open.
     *
     * @param panel which panel
     * @param toggle its button
     * @param content its node
     */
    private void show(Panel panel, Button toggle, VBox content) {
        boolean isOpen = toggles.isOpen(panel);
        String label = toggles.label(panel);
        toggle.setText(label);
        toggle.setAccessibleText(label + (isOpen ? OPEN_SUFFIX : CLOSED_SUFFIX));
        setShown(content, isOpen);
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
     * Builds the solution panel: a heading, the pattern with "Use
     * solution", and the explanation when the exercise has one.
     *
     * @param exercise the exercise
     * @param useSolution receives the solution when the button is pressed
     * @return the panel
     */
    private static VBox solutionPanel(Exercise exercise, Consumer<String> useSolution) {
        Label pattern = styledLabel(exercise.solution(), SOLUTION_PATTERN_CLASS);
        pattern.getStyleClass().add(MONO_CLASS);
        // Never shorten the pattern with "...": a cut-off regex looks whole.
        pattern.setMinWidth(Region.USE_PREF_SIZE);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button use = new Button(HelpText.USE_SOLUTION_LABEL);
        use.getStyleClass().add(SECONDARY_BUTTON_CLASS);
        use.setAccessibleText(HelpText.USE_SOLUTION_LABEL + ": " + exercise.solution());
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
}
