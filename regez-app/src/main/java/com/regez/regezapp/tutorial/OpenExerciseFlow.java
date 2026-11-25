/* *************************************************
 *  Purpose: Runs the Tutorial "Open in Workspace"
 *           flow: ask before overwriting the
 *           Workspace, then load the exercise's
 *           pattern and test strings and open the
 *           Workspace (TUT-14).
 ************************************************* */

package com.regez.regezapp.tutorial;

import com.regez.core.content.Exercise;
import com.regez.core.content.TestString;
import com.regez.regezapp.workspace.WorkspaceContract;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

/**
 * Loads an exercise into the Workspace. The dialog and the screen switch
 * are passed in, so the flow can be tested without a window.
 */
final class OpenExerciseFlow {

    private final WorkspaceContract workspace;
    private final BooleanSupplier confirmOverwrite;
    private final Runnable openWorkspace;

    /**
     * Creates the flow.
     *
     * @param workspace the Workspace the exercise is loaded into
     * @param confirmOverwrite shows the overwrite dialog and returns true
     *     if the learner confirmed
     * @param openWorkspace switches to the Workspace screen
     * @throws NullPointerException if any argument is null
     */
    OpenExerciseFlow(WorkspaceContract workspace, BooleanSupplier confirmOverwrite, Runnable openWorkspace) {
        this.workspace = Objects.requireNonNull(workspace, "workspace");
        this.confirmOverwrite = Objects.requireNonNull(confirmOverwrite, "confirmOverwrite");
        this.openWorkspace = Objects.requireNonNull(openWorkspace, "openWorkspace");
    }

    /**
     * Loads the exercise's pattern and every test string, one per line,
     * into the Workspace and opens it. When the Workspace already holds a
     * pattern or text the learner is asked first, and cancelling leaves
     * everything as it was. {@link WorkspaceContract#loadExercise} switches
     * to Text mode, breaks any link to a saved pattern, and leaves the
     * flags alone.
     *
     * @param exercise the exercise
     * @param pattern the pattern in the exercise's input
     * @return true if the exercise was loaded, false if the learner cancelled
     * @throws NullPointerException if either argument is null
     */
    boolean open(Exercise exercise, String pattern) {
        Objects.requireNonNull(exercise, "exercise");
        Objects.requireNonNull(pattern, "pattern");
        if (workspace.hasUnsavedWork() && !confirmOverwrite.getAsBoolean()) {
            return false;
        }
        workspace.loadExercise(pattern, testStrings(exercise));
        openWorkspace.run();
        return true;
    }

    /**
     * Lists an exercise's test strings in the order the chips show them,
     * should-match first.
     *
     * @param exercise the exercise
     * @return every test string in order
     * @throws NullPointerException if exercise is null
     */
    static List<String> testStrings(Exercise exercise) {
        Objects.requireNonNull(exercise, "exercise");
        return Stream.concat(exercise.shouldMatch().stream(), exercise.shouldNotMatch().stream())
                .map(TestString::string)
                .toList();
    }
}
