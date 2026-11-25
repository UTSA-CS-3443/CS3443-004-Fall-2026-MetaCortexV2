/* *************************************************
 *  Purpose: Controller for the Tutorial screen's
 *           lesson sidebar, lesson header, exercises,
 *           hints and solutions, Open in Workspace,
 *           Previous and Next, and Reset (TUT-1 to
 *           TUT-15).
 ************************************************* */

package com.regez.regezapp.tutorial;

import com.regez.core.content.Lesson;
import com.regez.core.storage.ProgressStore;
import com.regez.core.tutorial.LessonProgress;
import com.regez.regezapp.tutorial.ExplanationSegments.Segment;
import com.regez.regezapp.workspace.OverwriteDialog;
import com.regez.regezapp.workspace.WorkspaceContract;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.Window;

/**
 * Shows one lesson at a time. Navigation rules live in
 * {@link LessonNavigator}, the reset steps in {@link LessonResetFlow},
 * and the exercises in {@link ExerciseAccordion}; this class only
 * connects them to the screen.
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
    private VBox exerciseList;

    @FXML
    private Button previousButton;

    @FXML
    private Button nextButton;

    @FXML
    private Button resetButton;

    private List<LessonSidebarRow> rows = List.of();
    private LessonProgress progress;
    private LessonNavigator navigator;
    private LessonResetFlow resetFlow;
    private ExerciseAccordion exercises;
    private final ExerciseGrader grader = new ExerciseGrader();
    private OpenExerciseFlow openExerciseFlow;

    /**
     * Supplies the lessons and the store their progress is saved in, builds
     * the sidebar, and shows the first lesson. The navigation and Reset
     * buttons stay disabled until this is called.
     *
     * @param lessonsInOrder the lessons in display order
     * @param store the store the Tutorial reads and resets progress in
     * @throws NullPointerException if either argument is null
     * @throws IllegalArgumentException if lessonsInOrder is empty
     */
    public void setLessons(List<Lesson> lessonsInOrder, ProgressStore store) {
        // Build everything before assigning, so bad arguments leave the
        // screen as it was.
        List<Lesson> lessons = List.copyOf(lessonsInOrder);
        LessonProgress newProgress = new LessonProgress(store);
        LessonNavigator newNavigator = new LessonNavigator(lessons.size());
        List<LessonSidebarRow> newRows = new ArrayList<>();
        for (int i = 0; i < lessons.size(); i++) {
            int index = i;
            newRows.add(new LessonSidebarRow(lessons.get(i), i, () -> select(index)));
        }

        progress = newProgress;
        navigator = newNavigator;
        resetFlow =
                new LessonResetFlow(newProgress, this::confirmReset, this::stopExerciseGrading, this::showResetFailed);
        exercises = new ExerciseAccordion(
                exerciseList, store, grader, new ExerciseActions(this::refresh, this::openInWorkspace));
        rows = List.copyOf(newRows);
        lessonList
                .getChildren()
                .setAll(rows.stream().map(LessonSidebarRow::node).toList());
        resetButton.setDisable(false);
        select(0);
    }

    /**
     * Provides the Workspace that "Open in Workspace" loads exercises into
     * (TUT-14), and the way to switch to it.
     *
     * @param workspace the Workspace contract
     * @param openWorkspace switches to the Workspace screen
     * @throws NullPointerException if either argument is null
     */
    public void setWorkspace(WorkspaceContract workspace, Runnable openWorkspace) {
        openExerciseFlow =
                new OpenExerciseFlow(workspace, () -> OverwriteDialog.confirmOverwrite(window()), openWorkspace);
    }

    /**
     * Re-reads every lesson's progress and redraws the sidebar statuses and
     * the shown lesson's solved count, so progress saved since the screen
     * was last drawn appears. Does nothing before lessons are supplied.
     */
    public void refresh() {
        if (rows.isEmpty()) {
            return;
        }
        for (LessonSidebarRow row : rows) {
            row.setStatus(progress.statusOf(row.lesson()));
        }
        Lesson lesson = selectedLesson();
        solvedSummary.setText(LessonText.solvedSummary(
                progress.solvedCount(lesson), lesson.exercises().size()));
    }

    /**
     * Shows the lesson at an index and marks its sidebar row.
     *
     * @param index the lesson's 0-based index
     */
    private void select(int index) {
        navigator.select(index);
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).setSelected(i == index);
        }
        Lesson lesson = selectedLesson();
        lessonPosition.setText(LessonText.position(index, navigator.lessonCount()));
        lessonTitle.setText(lesson.title());
        showExplanation(lesson.explanation());
        exercises.show(lesson);
        previousButton.setDisable(!navigator.canGoPrevious());
        nextButton.setDisable(!navigator.canGoNext());
        refresh();
    }

    /** @return the lesson the screen shows */
    private Lesson selectedLesson() {
        return rows.get(navigator.selectedIndex()).lesson();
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

    /** Shows the previous lesson. The button is disabled on the first lesson. */
    @FXML
    private void showPrevious() {
        navigator.previous();
        select(navigator.selectedIndex());
    }

    /** Shows the next lesson. The button is disabled on the last lesson. */
    @FXML
    private void showNext() {
        navigator.next();
        select(navigator.selectedIndex());
    }

    /**
     * Resets the shown lesson after the learner confirms, then reloads its
     * exercises and redraws so the screen shows what was cleared, even if
     * a failed write left the lesson only partly reset.
     */
    @FXML
    private void confirmAndReset() {
        Lesson lesson = selectedLesson();
        if (resetFlow.reset(lesson)) {
            exercises.show(lesson);
            refresh();
        }
    }

    /**
     * Opens an exercise's current pattern and test strings in the
     * Workspace. Does nothing, apart from a log line, if the shell never
     * supplied the Workspace.
     *
     * @param exercise the exercise's state
     */
    private void openInWorkspace(ExerciseState exercise) {
        if (openExerciseFlow == null) {
            LOG.log(Level.WARNING, "Open in Workspace pressed before the Workspace was set");
            return;
        }
        openExerciseFlow.open(exercise.exercise(), exercise.pattern());
    }

    /**
     * Shows the Reset confirmation over this screen.
     *
     * @param lessonTitle the title of the lesson to reset
     * @return true if the learner confirmed
     */
    private boolean confirmReset(String lessonTitle) {
        return TutorialDialogs.confirmReset(window(), lessonTitle);
    }

    /**
     * Stops a lesson's grading before it is reset, so a late result cannot
     * save an old pattern over it, even while the Reset-failed dialog is open.
     *
     * @param lesson the lesson about to be reset
     */
    private void stopExerciseGrading(Lesson lesson) {
        exercises.stopGrading(lesson);
    }

    /** Shows the Reset-failed message over this screen. */
    private void showResetFailed() {
        TutorialDialogs.showResetFailed(window());
    }

    /**
     * Finds the window this screen is shown in, for dialog ownership.
     *
     * @return the window
     * @throws NullPointerException if the screen is not in a scene
     */
    private Window window() {
        return Objects.requireNonNull(resetButton.getScene(), "Tutorial is not in a scene")
                .getWindow();
    }
}
