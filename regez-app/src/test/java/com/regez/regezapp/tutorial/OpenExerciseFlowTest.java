/* *************************************************
 *  Purpose: Tests OpenExerciseFlow, the Tutorial
 *           "Open in Workspace" flow that asks before
 *           overwriting the Workspace (TUT-14).
 ************************************************* */

package com.regez.regezapp.tutorial;

import static com.regez.regezapp.tutorial.ExerciseFixtures.HEX_DIGIT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.regezapp.workspace.WorkspaceContract;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OpenExerciseFlowTest {

    private static final String PATTERN = "[0-9a-f]";
    private static final List<String> HEX_TEST_STRINGS = List.of("a", "7", "F", "g");

    private final RecordingWorkspace workspace = new RecordingWorkspace();
    private int confirmCalls;
    private int openCalls;

    @Test
    void emptyWorkspaceLoadsWithoutAsking() {
        boolean isOpened = flowAnswering(false).open(HEX_DIGIT, PATTERN);

        assertTrue(isOpened);
        assertEquals(0, confirmCalls);
        assertEquals(PATTERN, workspace.loadedPattern);
        assertEquals(1, openCalls);
    }

    @Test
    void loadsEveryTestStringShouldMatchFirst() {
        flowAnswering(true).open(HEX_DIGIT, PATTERN);

        assertEquals(HEX_TEST_STRINGS, workspace.loadedTestStrings);
    }

    @Test
    void workspaceWithAPatternAsksAndLoadsWhenConfirmed() {
        workspace.hasPattern = true;

        boolean isOpened = flowAnswering(true).open(HEX_DIGIT, PATTERN);

        assertTrue(isOpened);
        assertEquals(1, confirmCalls);
        assertEquals(PATTERN, workspace.loadedPattern);
        assertEquals(1, openCalls);
    }

    @Test
    void workspaceWithOnlyTextStillAsks() {
        workspace.hasText = true;

        flowAnswering(false).open(HEX_DIGIT, PATTERN);

        assertEquals(1, confirmCalls);
        assertNull(workspace.loadedPattern);
    }

    @Test
    void cancellingChangesNothing() {
        workspace.hasPattern = true;
        workspace.hasText = true;

        boolean isOpened = flowAnswering(false).open(HEX_DIGIT, PATTERN);

        assertFalse(isOpened);
        assertNull(workspace.loadedPattern);
        assertEquals(0, openCalls);
    }

    @Test
    void emptyPatternIsStillLoadedWithTheTestStrings() {
        flowAnswering(true).open(HEX_DIGIT, "");

        assertEquals("", workspace.loadedPattern);
        assertEquals(HEX_TEST_STRINGS, workspace.loadedTestStrings);
    }

    @Test
    void nullArgumentsAreRejected() {
        OpenExerciseFlow flow = flowAnswering(true);

        assertThrows(NullPointerException.class, () -> flow.open(null, PATTERN));
        assertThrows(NullPointerException.class, () -> flow.open(HEX_DIGIT, null));
        assertThrows(NullPointerException.class, () -> new OpenExerciseFlow(null, () -> true, () -> {}));
        assertThrows(NullPointerException.class, () -> new OpenExerciseFlow(workspace, null, () -> {}));
        assertThrows(NullPointerException.class, () -> new OpenExerciseFlow(workspace, () -> true, null));
    }

    /**
     * Builds a flow whose dialog always gives the same answer and counts
     * how often it is shown.
     *
     * @param answer what the learner "chooses"
     * @return the flow
     */
    private OpenExerciseFlow flowAnswering(boolean answer) {
        return new OpenExerciseFlow(
                workspace,
                () -> {
                    confirmCalls++;
                    return answer;
                },
                () -> openCalls++);
    }

    /** A Workspace that records what was loaded into it. */
    private static final class RecordingWorkspace implements WorkspaceContract {
        private boolean hasPattern;
        private boolean hasText;
        private String loadedPattern;
        private List<String> loadedTestStrings;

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
            throw new UnsupportedOperationException("Open in Workspace never loads a saved pattern");
        }

        @Override
        public void loadExercise(String pattern, List<String> testStrings) {
            loadedPattern = pattern;
            loadedTestStrings = testStrings;
        }

        @Override
        public void insertToken(String token) {
            throw new UnsupportedOperationException("Open in Workspace never inserts a token");
        }
    }
}
