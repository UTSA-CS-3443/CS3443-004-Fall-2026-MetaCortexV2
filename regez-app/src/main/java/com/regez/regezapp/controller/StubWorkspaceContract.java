/* *************************************************
 *  Purpose: Placeholder implementation of the
 *           Workspace contract so other screens can
 *           compile before the real Workspace exists.
 ************************************************* */

package com.regez.regezapp.controller;

import java.util.List;
import java.util.Set;

/**
 * Stub that returns no unsaved work and ignores all load/insert calls.
 * Replaced by the real Workspace controller when W-1 merges.
 */
public class StubWorkspaceContract implements WorkspaceContract {

    @Override
    public boolean hasUnsavedWork() {
        return false;
    }

    @Override
    public boolean hasPattern() {
        return false;
    }

    @Override
    public void loadPattern(String name, String pattern, Set<String> flags) {
        // no-op until the real Workspace is built
    }

    @Override
    public void loadExercise(String pattern, List<String> testStrings) {
        // no-op until the real Workspace is built
    }

    @Override
    public void insertToken(String token) {
        // no-op until the real Workspace is built
    }
}
