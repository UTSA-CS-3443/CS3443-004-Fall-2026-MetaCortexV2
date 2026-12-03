/* *************************************************
 *  Purpose: Tests PatternEditFlow, the Welcome "Edit"
 *           flow that asks before replacing the
 *           Workspace pattern and loads a linked
 *           pattern (WEL-4).
 ************************************************* */

package com.regez.regezapp.welcome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.model.storage.JsonPatternStore;
import com.regez.core.model.storage.JsonSettings;
import com.regez.core.model.storage.PatternStore;
import com.regez.core.model.storage.SavedPattern;
import com.regez.regezapp.workspace.PatternSaver;
import com.regez.regezapp.workspace.WorkspaceContract;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PatternEditFlowTest {

    private static final String NAME = "Digits";
    private static final String PATTERN = "\\d+";
    private static final String EDITED_PATTERN = "\\d{3}";

    @TempDir
    Path tempDir;

    private PatternStore store;
    private RecordingWorkspace workspace;
    private int confirmCalls;
    private int openCalls;

    @BeforeEach
    void setUp() {
        JsonSettings settings = new JsonSettings(tempDir.resolve("settings.json"));
        store = new JsonPatternStore(tempDir.resolve("patterns.json"), settings);
        store.create(NAME, PATTERN, Pattern.CASE_INSENSITIVE | Pattern.MULTILINE);
        workspace = new RecordingWorkspace();
    }

    private PatternEditFlow flowAnswering(boolean answer) {
        return new PatternEditFlow(
                workspace,
                () -> {
                    confirmCalls++;
                    return answer;
                },
                () -> openCalls++);
    }

    private SavedPattern saved() {
        return store.find(NAME).orElseThrow();
    }

    /** An empty Workspace loads at once, with no dialog. */
    @Test
    void editEmptyWorkspaceLoadsWithoutAsking() {
        boolean loaded = flowAnswering(false).edit(saved());

        assertTrue(loaded);
        assertEquals(0, confirmCalls);
        assertEquals(NAME, workspace.loadedName);
        assertEquals(PATTERN, workspace.loadedPattern);
        assertEquals(1, openCalls);
    }

    /** The saved flags bitmask arrives as flag characters. */
    @Test
    void editPassesSavedFlagsAsCharacters() {
        flowAnswering(true).edit(saved());

        assertEquals(Set.of("i", "m"), workspace.loadedFlags);
    }

    /** Text alone is kept, so there is nothing to confirm. */
    @Test
    void editWithOnlyTextLoadsWithoutAsking() {
        workspace.hasText = true;

        boolean loaded = flowAnswering(false).edit(saved());

        assertTrue(loaded);
        assertEquals(0, confirmCalls);
        assertEquals(NAME, workspace.loadedName);
        assertEquals(1, openCalls);
    }

    /** An existing pattern asks first, and confirming loads and opens. */
    @Test
    void editWithExistingPatternConfirmedLoads() {
        workspace.hasPattern = true;

        boolean loaded = flowAnswering(true).edit(saved());

        assertTrue(loaded);
        assertEquals(1, confirmCalls);
        assertEquals(NAME, workspace.loadedName);
        assertEquals(1, openCalls);
    }

    /** Cancelling the dialog loads nothing and stays on Welcome. */
    @Test
    void editWithExistingPatternCancelledChangesNothing() {
        workspace.hasPattern = true;

        boolean loaded = flowAnswering(false).edit(saved());

        assertFalse(loaded);
        assertEquals(1, confirmCalls);
        assertNull(workspace.loadedName);
        assertEquals(0, openCalls);
    }

    /** "Edit" then "Update" changes the saved entry rather than adding one. */
    @Test
    void editThenUpdateChangesExistingEntry() {
        int countBefore = store.getAll().size();
        flowAnswering(true).edit(saved());
        PatternSaver saver = new PatternSaver(store);

        saver.save(workspace.loadedName, EDITED_PATTERN, 0, false, prompt -> true);

        assertEquals(countBefore, store.getAll().size());
        assertEquals(EDITED_PATTERN, saved().getPattern());
    }

    @Test
    void editNullPatternThrows() {
        PatternEditFlow flow = flowAnswering(true);

        assertThrows(NullPointerException.class, () -> flow.edit(null));
    }

    @Test
    void constructorRejectsNullWorkspace() {
        assertThrows(NullPointerException.class, () -> new PatternEditFlow(null, () -> true, () -> {}));
    }

    /** Workspace double that records what was loaded. */
    private static final class RecordingWorkspace implements WorkspaceContract {
        private boolean hasPattern;
        private boolean hasText;
        private String loadedName;
        private String loadedPattern;
        private Set<String> loadedFlags;

        @Override
        public boolean hasUnsavedWork() {
            return hasPattern || hasText;
        }

        @Override
        public boolean hasPattern() {
            return hasPattern;
        }

        @Override
        public void loadPattern(String name, String pattern, Set<String> flags) {
            loadedName = name;
            loadedPattern = pattern;
            loadedFlags = flags;
        }

        @Override
        public void loadExercise(String pattern, List<String> testStrings) {
            throw new UnsupportedOperationException("Edit never loads an exercise");
        }

        @Override
        public void insertToken(String token) {
            throw new UnsupportedOperationException("Edit never inserts a token");
        }
    }
}
