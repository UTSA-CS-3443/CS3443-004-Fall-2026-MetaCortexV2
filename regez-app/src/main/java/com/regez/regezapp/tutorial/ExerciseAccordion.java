/* *************************************************
 *  Purpose: The Tutorial's list of exercises for one
 *           lesson, with at most one expanded at a
 *           time (TUT-4).
 ************************************************* */

package com.regez.regezapp.tutorial;

import com.regez.core.content.Exercise;
import com.regez.core.content.Lesson;
import com.regez.core.grading.ExerciseStatus;
import com.regez.core.storage.ProgressStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javafx.scene.layout.VBox;

/**
 * Builds an {@link ExercisePane} per exercise into a container and keeps
 * only one expanded. Showing a lesson first expands its first unsolved
 * exercise, or the first exercise if all are solved.
 */
final class ExerciseAccordion {

    private final VBox container;
    private final ProgressStore store;
    private final ExerciseGrader grader;
    private final Runnable onStatusChanged;
    private List<ExercisePane> panes = List.of();

    /**
     * Creates an accordion that fills the given container.
     *
     * @param container the node the exercise panes are added to
     * @param store the store exercise progress is read from and saved to
     * @param grader grades patterns in the background
     * @param onStatusChanged runs after Submit changes an exercise's status
     * @throws NullPointerException if any argument is null
     */
    ExerciseAccordion(VBox container, ProgressStore store, ExerciseGrader grader, Runnable onStatusChanged) {
        this.container = Objects.requireNonNull(container, "container");
        this.store = Objects.requireNonNull(store, "store");
        this.grader = Objects.requireNonNull(grader, "grader");
        this.onStatusChanged = Objects.requireNonNull(onStatusChanged, "onStatusChanged");
    }

    /**
     * Replaces the shown exercises with a lesson's, reading their saved
     * progress again. Grading for the old exercises is stopped before the
     * new ones are built.
     *
     * @param lesson the lesson to show
     * @throws NullPointerException if lesson is null
     */
    void show(Lesson lesson) {
        Objects.requireNonNull(lesson, "lesson");
        stopGrading();
        List<ExercisePane> newPanes = new ArrayList<>();
        for (Exercise exercise : lesson.exercises()) {
            ExerciseState state = new ExerciseState(exercise, store);
            newPanes.add(new ExercisePane(state, grader, this::toggle, onStatusChanged));
        }
        panes = List.copyOf(newPanes);
        container.getChildren().setAll(panes.stream().map(ExercisePane::node).toList());
        List<ExerciseStatus> statuses =
                panes.stream().map(pane -> pane.state().status()).toList();
        expand(panes.get(firstUnsolvedIndex(statuses)));
    }

    /**
     * Stops every pending and running grade for the shown exercises, so no
     * late result can save a pattern. Call before resetting the lesson.
     */
    void stopGrading() {
        panes.forEach(ExercisePane::dispose);
    }

    /**
     * Expands a pane, collapses the rest, and focuses its input; or
     * collapses it if it is already expanded.
     *
     * @param pane the clicked pane
     */
    private void toggle(ExercisePane pane) {
        if (pane.isExpanded()) {
            pane.setExpanded(false);
            return;
        }
        expand(pane);
        pane.focusInput();
    }

    /**
     * Expands one pane and collapses the others.
     *
     * @param pane the pane to expand
     */
    private void expand(ExercisePane pane) {
        for (ExercisePane each : panes) {
            each.setExpanded(each == pane);
        }
    }

    /**
     * Finds the exercise a lesson opens on.
     *
     * @param statuses each exercise's status, in order; never empty, since
     *     a lesson always has at least one exercise
     * @return the index of the first exercise not solved, or 0 if all are
     * @throws IllegalArgumentException if statuses is empty
     */
    static int firstUnsolvedIndex(List<ExerciseStatus> statuses) {
        if (statuses.isEmpty()) {
            throw new IllegalArgumentException("A lesson has at least one exercise");
        }
        for (int i = 0; i < statuses.size(); i++) {
            if (statuses.get(i) != ExerciseStatus.SOLVED) {
                return i;
            }
        }
        return 0;
    }
}
