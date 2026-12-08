/* *************************************************
 *  Purpose: Defines the entry points other screens
 *           use to push work into the Workspace.
 ************************************************* */

package com.regez.regezapp.controller;

import java.util.List;
import java.util.Set;

/**
 * Entry points that Welcome, Tutorial, and Reference use to push work
 * into the Workspace without depending on its implementation.
 *
 * @see StubWorkspaceContract
 */
public interface WorkspaceContract {

    /**
     * Check whether the Workspace has unsaved work that would be lost.
     *
     * @return true when the pattern input or Text mode box is not empty
     */
    boolean hasUnsavedWork();

    /**
     * Check whether the pattern input holds a pattern that loading a
     * saved one would replace. Welcome "Edit" asks before replacing it
     * (WEL-4); the text is kept, so text alone is not checked.
     *
     * @return true when the pattern input is not empty
     */
    boolean hasPattern();

    /**
     * Replace the pattern and flags and link to the saved entry, keeping
     * the text and mode as they are. Called by Welcome "Edit" (WEL-4).
     *
     * @param name    the saved pattern's display name
     * @param pattern the regex pattern string
     * @param flags   flag characters enabled (e.g. "i", "m", "s", "x")
     */
    void loadPattern(String name, String pattern, Set<String> flags);

    /**
     * Switch to Text mode, replace pattern and text, break any saved link,
     * leave flags unchanged. Called by Tutorial "Open in Workspace" (TUT-14).
     *
     * @param pattern     the regex pattern string
     * @param testStrings test strings placed one per line in the text box
     */
    void loadExercise(String pattern, List<String> testStrings);

    /**
     * Insert a token at the pattern input's last cursor position without
     * replacing the rest of the pattern. Preserves the saved-entry link.
     * Called by Reference click (REF-4).
     *
     * @param token the token text to insert
     */
    void insertToken(String token);
}
