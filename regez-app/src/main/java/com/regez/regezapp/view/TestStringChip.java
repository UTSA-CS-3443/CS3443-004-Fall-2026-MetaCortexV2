/* *************************************************
 *  Purpose: One test string in an exercise's "Should
 *           match" or "Should not match" list, showing
 *           pass or fail with an icon and a word, not
 *           color alone (TUT-5, TUT-6, TUT-12).
 ************************************************* */

package com.regez.regezapp.view;

import com.regez.core.model.grading.TestCaseOutcome;
import com.regez.regezapp.controller.ExerciseText;
import java.util.Map;
import java.util.Objects;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.shape.SVGPath;

/** A chip whose icon, label, and style follow its test string's outcome. */
final class TestStringChip {

    private static final String CHIP_CLASS = "exercise-chip";
    private static final String ICON_CLASS = "exercise-chip-icon";
    private static final String TEXT_CLASS = "exercise-chip-text";
    private static final String OUTCOME_CLASS = "exercise-chip-outcome";
    private static final String MONO_CLASS = "mono";
    private static final String ACCESSIBLE_SEPARATOR = ", ";

    /** Icon outlines, drawn as strokes in a 14 by 14 box. */
    private static final Map<TestCaseOutcome, String> ICON_PATHS = Map.of(
            TestCaseOutcome.PASS, "M2 7.5 L5.5 11 L12 3.5",
            TestCaseOutcome.FAIL, "M3 3 L11 11 M11 3 L3 11",
            TestCaseOutcome.NEUTRAL, "M3 7 L11 7");

    private static final Map<TestCaseOutcome, PseudoClass> OUTCOME_STYLES = Map.of(
            TestCaseOutcome.PASS, PseudoClass.getPseudoClass("pass"),
            TestCaseOutcome.FAIL, PseudoClass.getPseudoClass("fail"),
            TestCaseOutcome.NEUTRAL, PseudoClass.getPseudoClass("neutral"));

    private final HBox root = new HBox();
    private final SVGPath icon = new SVGPath();
    private final Label outcomeLabel = new Label();
    private final String displayText;

    /**
     * Builds a chip showing its test string as not checked.
     *
     * @param testString the test string
     * @throws NullPointerException if testString is null
     */
    TestStringChip(String testString) {
        displayText = ExerciseText.displayString(testString);
        Label text = new Label(displayText);
        text.getStyleClass().addAll(TEXT_CLASS, MONO_CLASS);
        icon.getStyleClass().add(ICON_CLASS);
        outcomeLabel.getStyleClass().add(OUTCOME_CLASS);
        root.getChildren().addAll(icon, text, outcomeLabel);
        root.getStyleClass().add(CHIP_CLASS);
        setOutcome(TestCaseOutcome.NEUTRAL);
    }

    /** @return the chip's node, for adding to a list */
    Node node() {
        return root;
    }

    /**
     * Shows a grading outcome.
     *
     * @param outcome the test string's outcome
     * @throws NullPointerException if outcome is null
     */
    void setOutcome(TestCaseOutcome outcome) {
        Objects.requireNonNull(outcome, "outcome");
        String label = ExerciseText.outcomeLabel(outcome);
        icon.setContent(ICON_PATHS.get(outcome));
        outcomeLabel.setText(label);
        OUTCOME_STYLES.forEach((key, style) -> root.pseudoClassStateChanged(style, key == outcome));
        root.setAccessibleText(displayText + ACCESSIBLE_SEPARATOR + label);
    }
}
