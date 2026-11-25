/* *************************************************
 *  Purpose: One lesson's button in the Tutorial
 *           sidebar: its number, title, and status
 *           label, filled when selected (TUT-1, TUT-2).
 ************************************************* */

package com.regez.regezapp.tutorial;

import com.regez.core.content.Lesson;
import com.regez.core.grading.LessonStatus;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

/**
 * A sidebar row. Every label keeps its preferred width, so the sidebar
 * grows to fit the longest title instead of truncating it, and the status
 * column always reserves room for the longest status, so the sidebar does
 * not change width as statuses change.
 */
final class LessonSidebarRow {

    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");
    private static final String ROW_CLASS = "lesson-row";
    private static final String NUMBER_CLASS = "lesson-row-number";
    private static final String TITLE_CLASS = "lesson-row-title";
    private static final String STATUS_CLASS = "lesson-row-status";

    private final Button button = new Button();
    private final Label status = new Label();
    private final String accessibleName;

    /**
     * Builds the row for a lesson.
     *
     * @param lesson the lesson
     * @param index the lesson's 0-based index
     * @param onSelect runs when the row is clicked
     */
    LessonSidebarRow(Lesson lesson, int index, Runnable onSelect) {
        accessibleName = "Lesson " + LessonText.number(index) + ", " + lesson.title();

        Label number = fixedWidthLabel(String.valueOf(LessonText.number(index)), NUMBER_CLASS);
        Label title = fixedWidthLabel(lesson.title(), TITLE_CLASS);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox content = new HBox(number, title, spacer, statusColumn());
        content.getStyleClass().add("lesson-row-content");

        button.setGraphic(content);
        button.setMaxWidth(Double.MAX_VALUE);
        button.getStyleClass().add(ROW_CLASS);
        button.setOnAction(event -> onSelect.run());
        setStatus(LessonStatus.NOT_STARTED);
    }

    /** @return the row's button, for adding to the sidebar */
    Button getButton() {
        return button;
    }

    /**
     * Fills the row when it is the selected lesson.
     *
     * @param isSelected true if this row's lesson is shown
     */
    void setSelected(boolean isSelected) {
        button.pseudoClassStateChanged(SELECTED, isSelected);
    }

    /**
     * Shows the lesson's status.
     *
     * @param lessonStatus the lesson's current status
     */
    void setStatus(LessonStatus lessonStatus) {
        String label = LessonText.statusLabel(lessonStatus);
        status.setText(label);
        button.setAccessibleText(label.isEmpty() ? accessibleName : accessibleName + ", " + label);
    }

    /**
     * Builds the status column: the visible status over an invisible copy
     * of the longest label, which keeps the column's width constant.
     *
     * @return the status column
     */
    private StackPane statusColumn() {
        Label reserve = fixedWidthLabel(LessonText.LONGEST_STATUS_LABEL, STATUS_CLASS);
        reserve.setVisible(false);
        status.getStyleClass().add(STATUS_CLASS);
        status.setMinWidth(Region.USE_PREF_SIZE);
        StackPane column = new StackPane(reserve, status);
        StackPane.setAlignment(status, Pos.CENTER_RIGHT);
        return column;
    }

    /**
     * Creates a label that never shrinks below its text width.
     *
     * @param text the label text
     * @param styleClass the label's style class
     * @return the label
     */
    private static Label fixedWidthLabel(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().add(styleClass);
        label.setMinWidth(Region.USE_PREF_SIZE);
        return label;
    }
}
