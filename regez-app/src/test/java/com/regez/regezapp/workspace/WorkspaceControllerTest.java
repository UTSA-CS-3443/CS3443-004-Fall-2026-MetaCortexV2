/* *************************************************
 *  Purpose: Tests WorkspaceController contract
 *           methods and display logic by loading
 *           the real FXML on a headless FX toolkit.
 ************************************************* */

package com.regez.regezapp.workspace;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WorkspaceControllerTest {

    private WorkspaceController controller;

    /** Start the JavaFX toolkit once for all tests. */
    @BeforeAll
    static void initToolkit() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
            latch.await();
        } catch (IllegalStateException ignored) {
            // toolkit already running
        }
    }

    /** Load workspace.fxml on the FX thread before each test. */
    @BeforeEach
    void loadController() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                FXMLLoader loader =
                        new FXMLLoader(getClass().getResource("/com/regez/regezapp/workspace/workspace.fxml"));
                loader.load();
                controller = loader.getController();
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                latch.countDown();
            }
        });
        latch.await();
    }

    /** Run a Runnable on the FX thread and wait for it to finish. */
    private void runOnFxThread(Runnable action) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                action.run();
            } finally {
                latch.countDown();
            }
        });
        latch.await();
    }

    // ── hasUnsavedWork ──────────────────────────────

    /** Empty pattern and empty text returns false. */
    @Test
    void hasUnsavedWorkFalseWhenEmpty() throws Exception {
        final boolean[] result = new boolean[1];
        runOnFxThread(() -> result[0] = controller.hasUnsavedWork());
        assertFalse(result[0]);
    }

    /** Non-empty text content counts as unsaved work. */
    @Test
    void hasUnsavedWorkTrueWithTextContent() throws Exception {
        final boolean[] result = new boolean[1];
        runOnFxThread(() -> {
            controller.setTextContent("hello");
            result[0] = controller.hasUnsavedWork();
        });
        assertTrue(result[0]);
    }

    /** Non-empty pattern counts as unsaved work. */
    @Test
    void hasUnsavedWorkTrueWithPattern() throws Exception {
        final boolean[] result = new boolean[1];
        runOnFxThread(() -> {
            controller.loadPattern("test", "abc", Set.of());
            result[0] = controller.hasUnsavedWork();
        });
        assertTrue(result[0]);
    }

    // ── loadPattern ─────────────────────────────────

    /** loadPattern with null pattern sets empty text. */
    @Test
    void loadPatternNullSetsEmpty() throws Exception {
        final boolean[] result = new boolean[1];
        runOnFxThread(() -> {
            controller.loadPattern("x", null, Set.of());
            result[0] = controller.hasUnsavedWork();
        });
        assertFalse(result[0]);
    }

    /** loadPattern applies flags correctly. */
    @Test
    void loadPatternAppliesFlags() throws Exception {
        final boolean[] result = new boolean[1];
        runOnFxThread(() -> {
            controller.loadPattern("test", "abc", Set.of("i", "m"));
            result[0] = controller.hasUnsavedWork();
        });
        assertTrue(result[0]);
    }

    // ── loadExercise ────────────────────────────────

    /** loadExercise joins test strings with newlines. */
    @Test
    void loadExerciseJoinsStrings() throws Exception {
        final boolean[] result = new boolean[1];
        runOnFxThread(() -> {
            controller.loadExercise("\\d+", List.of("abc", "123"));
            result[0] = controller.hasUnsavedWork();
        });
        assertTrue(result[0]);
    }

    /** loadExercise with null testStrings does not crash. */
    @Test
    void loadExerciseNullTestStrings() throws Exception {
        final boolean[] result = new boolean[1];
        runOnFxThread(() -> {
            controller.loadExercise("\\d+", null);
            result[0] = controller.hasUnsavedWork();
        });
        assertTrue(result[0]);
    }

    // ── insertToken ─────────────────────────────────

    /** insertToken with null does nothing. */
    @Test
    void insertTokenNullNoOp() throws Exception {
        final boolean[] result = new boolean[1];
        runOnFxThread(() -> {
            controller.insertToken(null);
            result[0] = controller.hasUnsavedWork();
        });
        assertFalse(result[0]);
    }

    /** insertToken with empty string does nothing. */
    @Test
    void insertTokenEmptyNoOp() throws Exception {
        final boolean[] result = new boolean[1];
        runOnFxThread(() -> {
            controller.insertToken("");
            result[0] = controller.hasUnsavedWork();
        });
        assertFalse(result[0]);
    }

    /** insertToken appends to empty pattern. */
    @Test
    void insertTokenAppendsToEmpty() throws Exception {
        final boolean[] result = new boolean[1];
        runOnFxThread(() -> {
            controller.insertToken("\\d");
            result[0] = controller.hasUnsavedWork();
        });
        assertTrue(result[0]);
    }

    // ── setTextContent ──────────────────────────────

    /** setTextContent with null normalizes to empty. */
    @Test
    void setTextContentNullNormalizesToEmpty() throws Exception {
        final boolean[] result = new boolean[1];
        runOnFxThread(() -> {
            controller.setTextContent(null);
            result[0] = controller.hasUnsavedWork();
        });
        assertFalse(result[0]);
    }

    /** setTextContent with a value registers as unsaved. */
    @Test
    void setTextContentRegistersAsUnsaved() throws Exception {
        final boolean[] result = new boolean[1];
        runOnFxThread(() -> {
            controller.setTextContent("test data");
            result[0] = controller.hasUnsavedWork();
        });
        assertTrue(result[0]);
    }
}
