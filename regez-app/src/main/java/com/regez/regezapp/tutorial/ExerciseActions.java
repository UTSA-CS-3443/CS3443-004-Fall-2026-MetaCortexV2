/* *************************************************
 *  Purpose: What an exercise asks the Tutorial
 *           screen to do: redraw after a status
 *           change, and open the exercise in the
 *           Workspace (TUT-11, TUT-14).
 ************************************************* */

package com.regez.regezapp.tutorial;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * Callbacks the accordion passes to every exercise pane, kept together
 * so adding one does not change every constructor between the screen
 * and the pane.
 *
 * @param onStatusChanged runs after Submit changes an exercise's status
 * @param onOpenInWorkspace receives an exercise's state when the learner
 *     presses "Open in Workspace"
 */
record ExerciseActions(Runnable onStatusChanged, Consumer<ExerciseState> onOpenInWorkspace) {

    /**
     * Validates the callbacks.
     *
     * @throws NullPointerException if either callback is null
     */
    ExerciseActions {
        Objects.requireNonNull(onStatusChanged, "onStatusChanged");
        Objects.requireNonNull(onOpenInWorkspace, "onOpenInWorkspace");
    }
}
