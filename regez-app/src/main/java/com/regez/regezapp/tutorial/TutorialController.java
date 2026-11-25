/* *************************************************
 *  Purpose: Controller for the Tutorial screen's
 *           lesson sidebar, lesson header, Previous
 *           and Next navigation, and Reset (TUT-1,
 *           TUT-2, TUT-3, TUT-13, TUT-15).
 ************************************************* */

package com.regez.regezapp.tutorial;

import com.regez.core.content.Lesson;
import com.regez.core.storage.ProgressStore;
import com.regez.core.tutorial.LessonProgress;
import com.regez.regezapp.tutorial.ExplanationSegments.Segment;
import java.io.UncheckedIOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.ArrayList;
import java.util.List;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

/**
 * Shows one lesson at a time. Statuses are read from the progress store
 * each time the screen is refreshed, so changes saved elsewhere (by the
 * exercises, for example) appear when the learner returns.
 */
public class TutorialController {
    private static final Logger LOG = System.getLogger(TutorialController.class.getName());
    private static final String EXPLANATION_CLASS = "lesson-explanation-text";
    private static final String TOKEN_CLASS = "lesson-explanation-token";

    @FXML
    private VBox lessonList;

    @FXML
    private Label lessonPosition;

    @FXML
    private Label lessonTitle;

    @FXML
    private Label solvedSummary;

    @FXML
    private TextFlow lessonExplanation;

    @FXML
    private Button previousButton;

    @FXML
    private Button nextButton;

    @FXML
    private Button resetButton;

    private final List<LessonSidebarRow> rows = new ArrayList<>();
    private List<Lesson> lessons = List.of();
    private LessonProgress progress;
    private int selectedIndex;

    /**
     * Supplies the lessons and the store their progress is saved in, builds
     * the sidebar, and shows the first lesson.
     *
     * @param lessonsInOrder the lessons in display order
     * @param store the progress store shared with the rest of the app
     * @throws IllegalArgumentException if lessonsInOrder is empty
     */
    public void setLessons(List<Lesson> lessonsInOrder, ProgressStore store) {
        if (lessonsInOrder.isEmpty()) {
            throw new IllegalArgumentException("The tutorial needs at least one lesson");
        }
        lessons = List.copyOf(lessonsInOrder);
        progress = new LessonProgress(store);
        rows.clear();
        for (int i = 0; i < lessons.size(); i++) {
            int index = i;
            rows.add(new LessonSidebarRow(lessons.get(i), i, () -> select(index)));
        }
        lessonList
                .getChildren()
                .setAll(rows.stream().map(LessonSidebarRow::getButton).toList());
        select(0);
    }

    /**
     * Re-reads every lesson's progress and redraws the statuses and header.
     * Does nothing before lessons are supplied.
     */
    public void refresh() {
        if (lessons.isEmpty()) {
            return;
        }
        for (int i = 0; i < lessons.size(); i++) {
            rows.get(i).setStatus(progress.statusOf(lessons.get(i)));
        }
        Lesson lesson = lessons.get(selectedIndex);
        solvedSummary.setText(LessonText.solvedSummary(
                progress.solvedCount(lesson), lesson.exercises().size()));
    }

    /**
     * Shows the lesson at an index and marks its sidebar row.
     *
     * @param index the lesson's 0-based index
     */
    private void select(int index) {
        selectedIndex = index;
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).setSelected(i == index);
        }
        Lesson lesson = lessons.get(index);
        lessonPosition.setText(LessonText.position(index, lessons.size()));
        lessonTitle.setText(lesson.title());
        showExplanation(lesson.explanation());
        previousButton.setDisable(index == 0);
        nextButton.setDisable(index == lessons.size() - 1);
        refresh();
    }

    /**
     * Fills the explanation, with regex tokens in monospace.
     *
     * @param explanation the lesson's explanation text
     */
    private void showExplanation(String explanation) {
        List<Text> runs = new ArrayList<>();
        for (Segment segment : ExplanationSegments.split(explanation)) {
            Text run = new Text(segment.text());
            run.getStyleClass().add(segment.isToken() ? TOKEN_CLASS : EXPLANATION_CLASS);
            runs.add(run);
        }
        lessonExplanation.getChildren().setAll(runs);
    }

    @FXML
    private void showPrevious() {
        if (selectedIndex > 0) {
            select(selectedIndex - 1);
        }
    }

    @FXML
    private void showNext() {
        if (selectedIndex < lessons.size() - 1) {
            select(selectedIndex + 1);
        }
    }

    /** Clears the shown lesson's progress after the learner confirms. */
    @FXML
    private void confirmAndReset() {
        Lesson lesson = lessons.get(selectedIndex);
        if (!confirmReset(lesson)) {
            return;
        }
        try {
            progress.reset(lesson);
        } catch (UncheckedIOException e) {
            LOG.log(Level.ERROR, "Could not reset progress for " + lesson.id(), e);
            showResetFailed();
        }
        refresh();
    }

    /**
     * Asks whether to reset a lesson.
     *
     * @param lesson the lesson to reset
     * @return true if the learner chose "Reset"
     */
    private boolean confirmReset(Lesson lesson) {
        ButtonType reset = new ButtonType("Reset");
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(resetButton.getScene().getWindow());
        alert.setTitle("Reset lesson?");
        alert.setHeaderText("Reset \"" + lesson.title() + "\"?");
        alert.setContentText("Every exercise in this lesson goes back to not started and its pattern is cleared. "
                + "Other lessons are not affected. This cannot be undone.");
        alert.getButtonTypes().setAll(reset, ButtonType.CANCEL);
        return alert.showAndWait().filter(response -> response == reset).isPresent();
    }

    /** Tells the learner the reset could not be saved. */
    private void showResetFailed() {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(resetButton.getScene().getWindow());
        alert.setTitle("Reset failed");
        alert.setHeaderText("The lesson could not be fully reset.");
        alert.setContentText(
                "Your progress could not be saved. " + "Check that the RegEz storage folder can be read and written.");
        alert.showAndWait();
    }
}
