/* *************************************************
 *  Purpose: What an exercise asks the Tutorial
 *           screen to do: redraw after a status
 *           change, and open the exercise in the
 *           Workspace (TUT-11, TUT-14).
 ************************************************* */

package com.regez.regezapp.controller;

import com.regez.core.model.content.Exercise;
import java.util.Objects;
import java.util.function.BiConsumer;

/**
 * Callbacks the accordion passes to every exercise pane, kept together
 * so adding one does not change every constructor between the screen
 * and the pane.
 *
 * @param onStatusChanged runs after Submit changes an exercise's status
 * @param onOpenInWorkspace receives an exercise and the learner's current
 *     pattern when they press "Open in Workspace"
 */
public record ExerciseActions(Runnable onStatusChanged, BiConsumer<Exercise, String> onOpenInWorkspace) {

    /**
     * Validates the callbacks.
     *
     * @throws NullPointerException if either callback is null
     */
    public ExerciseActions {
        Objects.requireNonNull(onStatusChanged, "onStatusChanged");
        Objects.requireNonNull(onOpenInWorkspace, "onOpenInWorkspace");
    }
}
