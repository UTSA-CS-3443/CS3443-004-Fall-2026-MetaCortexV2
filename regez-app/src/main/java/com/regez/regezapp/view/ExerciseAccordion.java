/* *************************************************
 *  Purpose: The Tutorial's list of exercises for one
 *           lesson, with at most one expanded at a
 *           time (TUT-4).
 ************************************************* */

package com.regez.regezapp.view;

import com.regez.core.model.content.Exercise;
import com.regez.core.model.content.Lesson;
import com.regez.core.model.grading.ExerciseStatus;
import com.regez.core.model.storage.ProgressStore;
import com.regez.regezapp.controller.ExerciseActions;
import com.regez.regezapp.controller.ExerciseGrader;
import com.regez.regezapp.controller.ExerciseState;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import javafx.scene.layout.VBox;

/**
 * Builds an {@link ExercisePane} per exercise into a container and keeps
 * only one expanded. Showing a lesson first expands its first unsolved
 * exercise, or the first exercise if all are solved.
 */
public final class ExerciseAccordion {

    private final VBox container;
    private final ProgressStore store;
    private final ExerciseGrader grader;
    private final ExerciseActions actions;
    private List<ExercisePane> panes = List.of();
    /** Panes from lessons the learner left while their Submit was still running. */
    private final List<ExercisePane> departing = new ArrayList<>();

    /**
     * Creates an accordion that fills the given container.
     *
     * @param container the node the exercise panes are added to
     * @param store the store exercise progress is read from and saved to
     * @param grader grades patterns in the background
     * @param actions what the exercises ask the screen to do
     * @throws NullPointerException if any argument is null
     */
    public ExerciseAccordion(VBox container, ProgressStore store, ExerciseGrader grader, ExerciseActions actions) {
        this.container = Objects.requireNonNull(container, "container");
        this.store = Objects.requireNonNull(store, "store");
        this.grader = Objects.requireNonNull(grader, "grader");
        this.actions = Objects.requireNonNull(actions, "actions");
    }

    /**
     * Replaces the shown exercises with a lesson's, reading their saved
     * progress again. The old exercises keep the learner's work: an edit
     * not yet graded is saved, and a running Submit is left to finish. An
     * exercise whose Submit is still running keeps its state, so the
     * Submit's result is not later overwritten by a stale copy.
     *
     * @param lesson the lesson to show
     * @throws NullPointerException if lesson is null
     */
    public void show(Lesson lesson) {
        Objects.requireNonNull(lesson, "lesson");
        leaveShownPanes();
        List<ExerciseState> submittingStates =
                departing.stream().map(ExercisePane::state).toList();
        List<ExercisePane> newPanes = new ArrayList<>();
        for (Exercise exercise : lesson.exercises()) {
            ExerciseState state = stateFor(exercise, submittingStates, store);
            newPanes.add(new ExercisePane(state, grader, this::toggle, this::onSubmitFinished, actions));
        }
        panes = List.copyOf(newPanes);
        container.getChildren().setAll(panes.stream().map(ExercisePane::node).toList());
        List<ExerciseStatus> statuses =
                panes.stream().map(pane -> pane.state().status()).toList();
        expand(panes.get(firstUnsolvedIndex(statuses)));
    }

    /**
     * Stops every pending and running grade for a lesson's exercises,
     * including a Submit still running from an earlier visit to it, so no
     * late result can save a pattern over its reset. Submits running for
     * other lessons are left to finish. Call before resetting the lesson.
     *
     * @param lesson the lesson about to be reset
     * @throws NullPointerException if lesson is null
     */
    public void stopGrading(Lesson lesson) {
        Objects.requireNonNull(lesson, "lesson");
        Predicate<ExercisePane> isInResetLesson =
                pane -> isInLesson(pane.state().exercise(), lesson);
        panes.stream().filter(isInResetLesson).forEach(ExercisePane::dispose);
        departing.stream().filter(isInResetLesson).forEach(ExercisePane::dispose);
        departing.removeIf(isInResetLesson);
    }

    /**
     * Checks whether an exercise belongs to a lesson, by id.
     *
     * @param exercise the exercise
     * @param lesson the lesson
     * @return true if one of the lesson's exercises has the exercise's id
     * @throws NullPointerException if either argument is null
     */
    static boolean isInLesson(Exercise exercise, Lesson lesson) {
        String exerciseId = Objects.requireNonNull(exercise, "exercise").id();
        return Objects.requireNonNull(lesson, "lesson").exercises().stream()
                .anyMatch(each -> each.id().equals(exerciseId));
    }

    /**
     * Lets the shown panes save their work before they are replaced, and
     * keeps the ones whose Submit is still running so Reset can stop them.
     */
    private void leaveShownPanes() {
        departing.removeIf(pane -> !pane.isSubmitting());
        for (ExercisePane pane : panes) {
            if (pane.leave()) {
                departing.add(pane);
            }
        }
    }

    /**
     * Redraws the shown panes, since a Submit that finished on a pane the
     * learner left may have changed a state they share, or failed to save
     * it, then tells the screen.
     */
    private void onSubmitFinished() {
        panes.forEach(ExercisePane::refresh);
        actions.onStatusChanged().run();
    }

    /**
     * Finds the state to show an exercise with: the one a running Submit
     * still holds, so both see the same status and pattern, or else a
     * fresh one loaded from the store.
     *
     * @param exercise the exercise
     * @param submittingStates the states of panes whose Submit is running
     * @param store the store a fresh state is loaded from
     * @return the exercise's state
     * @throws NullPointerException if any argument is null
     */
    static ExerciseState stateFor(Exercise exercise, List<ExerciseState> submittingStates, ProgressStore store) {
        Objects.requireNonNull(exercise, "exercise");
        return submittingStates.stream()
                .filter(state -> state.exercise().id().equals(exercise.id()))
                .findFirst()
                .orElseGet(() -> new ExerciseState(exercise, store));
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
