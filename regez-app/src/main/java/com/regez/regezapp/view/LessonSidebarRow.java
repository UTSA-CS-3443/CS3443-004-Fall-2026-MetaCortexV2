/* *************************************************
 *  Purpose: One lesson's button in the Tutorial
 *           sidebar: its number, title, and status
 *           label, filled when selected (TUT-1, TUT-2).
 ************************************************* */

package com.regez.regezapp.view;

import com.regez.core.model.content.Lesson;
import com.regez.core.model.grading.LessonStatus;
import com.regez.regezapp.controller.LessonText;
import java.util.Objects;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

/**
 * A sidebar row. Every label's minimum width is its text width, so the
 * row never asks for less room than its title needs, and the status
 * column always reserves room for the longest status, so the row does
 * not change width as statuses change.
 */
public final class LessonSidebarRow {

    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");
    private static final String ROW_CLASS = "lesson-row";
    private static final String CONTENT_CLASS = "lesson-row-content";
    private static final String NUMBER_CLASS = "lesson-row-number";
    private static final String TITLE_CLASS = "lesson-row-title";
    private static final String STATUS_CLASS = "lesson-row-status";

    private final Lesson lesson;
    private final Button button = new Button();
    private final Label status = new Label();
    private final String accessibleName;

    /**
     * Builds the row for a lesson, showing it as not started until
     * {@link #setStatus} is called.
     *
     * @param lesson the lesson
     * @param index the lesson's 0-based index
     * @param onSelect runs when the row is clicked
     * @throws NullPointerException if lesson or onSelect is null
     * @throws IllegalArgumentException if index is negative
     */
    public LessonSidebarRow(Lesson lesson, int index, Runnable onSelect) {
        this.lesson = Objects.requireNonNull(lesson, "lesson");
        Objects.requireNonNull(onSelect, "onSelect");
        if (index < 0) {
            throw new IllegalArgumentException("Lesson index must not be negative, got " + index);
        }
        accessibleName = LessonText.name(index, lesson.title());

        Label number = fixedWidthLabel(String.valueOf(LessonText.number(index)), NUMBER_CLASS);
        Label title = fixedWidthLabel(lesson.title(), TITLE_CLASS);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox content = new HBox(number, title, spacer, statusColumn());
        content.getStyleClass().add(CONTENT_CLASS);

        button.setGraphic(content);
        button.setMaxWidth(Double.MAX_VALUE);
        button.getStyleClass().add(ROW_CLASS);
        button.setOnAction(event -> onSelect.run());
        setStatus(LessonStatus.NOT_STARTED);
    }

    /** @return the lesson this row shows */
    public Lesson lesson() {
        return lesson;
    }

    /** @return the row's node, for adding to the sidebar */
    public Node node() {
        return button;
    }

    /**
     * Fills the row when it is the selected lesson.
     *
     * @param isSelected true if this row's lesson is shown
     */
    public void setSelected(boolean isSelected) {
        button.pseudoClassStateChanged(SELECTED, isSelected);
    }

    /**
     * Shows the lesson's status, on screen and to screen readers.
     *
     * @param lessonStatus the lesson's current status
     */
    public void setStatus(LessonStatus lessonStatus) {
        status.setText(LessonText.statusLabel(lessonStatus));
        button.setAccessibleText(LessonText.nameWithStatus(accessibleName, lessonStatus));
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
     * Creates a label whose minimum width is its text width. The theme
     * must not set -fx-min-width on these labels, since a stylesheet value
     * overrides this one.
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
