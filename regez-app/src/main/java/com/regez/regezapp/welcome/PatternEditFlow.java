/* *************************************************
 *  Purpose: Runs the Welcome "Edit" flow: ask before
 *           replacing the Workspace pattern, then load
 *           the saved pattern linked to its entry and
 *           open the Workspace (WEL-4).
 ************************************************* */

package com.regez.regezapp.welcome;

import com.regez.core.model.matching.RegexFlags;
import com.regez.core.model.storage.SavedPattern;
import com.regez.regezapp.workspace.WorkspaceContract;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * Loads a saved pattern into the Workspace for editing. The dialog and
 * the screen switch are passed in, so the flow can be tested without a
 * window.
 */
final class PatternEditFlow {

    private final WorkspaceContract workspace;
    private final BooleanSupplier confirmOverwrite;
    private final Runnable openWorkspace;

    /**
     * Creates the flow.
     *
     * @param workspace the Workspace the pattern is loaded into
     * @param confirmOverwrite shows the replace-pattern dialog and returns
     *     true if the user confirmed
     * @param openWorkspace switches to the Workspace screen
     * @throws NullPointerException if any argument is null
     */
    PatternEditFlow(WorkspaceContract workspace, BooleanSupplier confirmOverwrite, Runnable openWorkspace) {
        this.workspace = Objects.requireNonNull(workspace, "workspace");
        this.confirmOverwrite = Objects.requireNonNull(confirmOverwrite, "confirmOverwrite");
        this.openWorkspace = Objects.requireNonNull(openWorkspace, "openWorkspace");
    }

    /**
     * Loads the entry into the Workspace and opens it. The Workspace text
     * is kept, so the user is asked first only when a pattern would be
     * replaced; cancelling leaves the Workspace and the current screen
     * unchanged.
     *
     * @param saved the entry to edit
     * @return true if the pattern was loaded, false if the user cancelled
     * @throws NullPointerException if saved is null
     */
    boolean edit(SavedPattern saved) {
        Objects.requireNonNull(saved, "saved");
        if (workspace.hasPattern() && !confirmOverwrite.getAsBoolean()) {
            return false;
        }
        workspace.loadPattern(saved.getName(), saved.getPattern(), RegexFlags.fromBitmask(saved.getFlags()));
        openWorkspace.run();
        return true;
    }
}
