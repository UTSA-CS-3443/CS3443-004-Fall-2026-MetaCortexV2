/* *************************************************
 *  Purpose: Exercises Reference token clicks against
 *           the real shell and Workspace (REF-4).
 ************************************************* */
package com.regez.regezapp.reference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.regezapp.FxTestSupport;
import com.regez.regezapp.shell.ShellController;
import com.regez.regezapp.workspace.WorkspaceContract;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.io.TempDir;

/** Runs on Linux with a display, or with -Dregez.fx.tests=true on macOS/Linux. */
@EnabledIf("hasDisplay")
class ReferenceTokenInsertionTest {
    @TempDir
    Path temporaryHome;

    private Stage stage;
    private BorderPane shell;
    private Node workspace;
    private TextField pattern;
    private WorkspaceContract workspaceApi;

    /**
     * CI supplies DISPLAY on Linux. macOS runs are opt-in. Windows is excluded
     * because redirecting user.home does not isolate its APPDATA storage.
     *
     * @return true when these tests have a supported display environment
     */
    static boolean hasDisplay() {
        String os = System.getProperty("os.name");
        String display = System.getenv("DISPLAY");
        boolean linux = os.startsWith("Linux");
        boolean mac = os.startsWith("Mac");
        return (linux && display != null && !display.isBlank())
                || ((linux || mac) && Boolean.getBoolean("regez.fx.tests"));
    }

    /**
     * Opens the real shell using temporary storage and shows Workspace.
     *
     * @throws Exception if loading or FX-thread setup fails
     */
    @BeforeEach
    void openShell() throws Exception {
        FxTestSupport.run(() -> {
            String originalHome = System.getProperty("user.home");
            try {
                System.setProperty("user.home", temporaryHome.toString());
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/regez/regezapp/shell/shell.fxml"));
                shell = loader.load();
                workspaceApi = ((ShellController) loader.getController()).getWorkspaceContract();
            } finally {
                System.setProperty("user.home", originalHome);
            }
            stage = new Stage();
            Scene scene = new Scene(shell, 1280, 800);
            scene.getStylesheets()
                    .add(getClass()
                            .getResource("/com/regez/regezapp/shell/theme-light.css")
                            .toExternalForm());
            stage.setScene(scene);
            stage.show();
            tab("workspaceTab").fire();
            workspace = shell.getCenter();
            pattern = (TextField) shell.lookup("#patternInput");
            shell.applyCss();
            shell.layout();
            return null;
        });
    }

    /**
     * Closes the test window while leaving the shared toolkit available.
     *
     * @throws Exception if the FX-thread cleanup fails
     */
    @AfterEach
    void closeShell() throws Exception {
        FxTestSupport.run(() -> {
            if (stage != null) stage.close();
            return null;
        });
    }

    /** Catches appending, replacing the pattern, replacing a selection, or failing to navigate. */
    @Test
    void insertsAtTheRememberedCursorWithoutReplacingSelectedText() throws Exception {
        FxTestSupport.run(() -> {
            pattern.setText("abcXYZ");
            return null;
        });
        focusPattern();
        FxTestSupport.run(() -> {
            pattern.selectRange(1, 3);
            openReference();
            token("\\d").fire();
            assertEquals("abc\\dXYZ", pattern.getText());
            assertSame(workspace, shell.getCenter());
            openReference();
            token("+").fire();
            assertEquals("abc\\d+XYZ", pattern.getText());
            return null;
        });
    }

    /** Focusing at zero need not fire a caret-change event, but must remember that cursor. */
    @Test
    void insertsAtZeroAfterFirstFocusWithoutMovingTheCaret() throws Exception {
        FxTestSupport.run(() -> {
            pattern.setText("abc");
            assertEquals(0, pattern.getCaretPosition());
            return null;
        });
        focusPattern();
        FxTestSupport.run(() -> {
            openReference();
            token("\\d").fire();
            assertEquals("\\dabc", pattern.getText());
            return null;
        });
    }

    /** Catches treating a programmatically loaded pattern as a remembered user cursor. */
    @Test
    void appendsWhenThePatternInputWasNeverFocused() throws Exception {
        FxTestSupport.run(() -> {
            assertFalse(pattern.isFocused());
            pattern.setText("abc");
            openReference();
            token("\\d").fire();
            assertEquals("abc\\d", pattern.getText());
            return null;
        });
    }

    /** Hidden programmatic caret changes must not count as the learner's first cursor. */
    @Test
    void stillAppendsAfterLoadingAnotherPatternWithoutFocusingTheInput() throws Exception {
        FxTestSupport.run(() -> {
            openReference();
            token("\\d").fire();
            workspaceApi.loadPattern("Letters", "abc", Set.of("i"));
            assertFalse(pattern.isFocused());
            openReference();
            token("+").fire();
            assertEquals("abc+", pattern.getText());
            assertTrue(((ToggleButton) shell.lookup("#flagI")).isSelected());
            return null;
        });
    }

    /** Loading a saved pattern starts a fresh insertion cursor even after prior editing. */
    @Test
    void loadingAPatternResetsTheRememberedCursor() throws Exception {
        assertLoadResetsCursor(false);
    }

    /** Exercises replace the input too, so they must not inherit another pattern's cursor. */
    @Test
    void loadingAnExerciseResetsTheRememberedCursor() throws Exception {
        assertLoadResetsCursor(true);
    }

    /**
     * Edits at a middle cursor, leaves Workspace, loads new input, then chooses a token.
     *
     * @param exercise true to load an exercise, false to load a saved pattern
     * @throws Exception if setup, focus, or an assertion fails on the FX thread
     */
    private void assertLoadResetsCursor(boolean exercise) throws Exception {
        FxTestSupport.run(() -> {
            pattern.setText("old pattern");
            return null;
        });
        focusPattern();
        FxTestSupport.run(() -> {
            pattern.positionCaret(1);
            tab("homeTab").requestFocus();
            tab("homeTab").fire();
            if (exercise) {
                workspaceApi.loadExercise("abc", List.of("abc"));
            } else {
                workspaceApi.loadPattern("Letters", "abc", Set.of());
            }
            openReference();
            token("+").fire();
            assertEquals("abc+", pattern.getText());
            return null;
        });
    }

    /** Uses the bundled placeholders so content and the actual click handler stay connected. */
    @Test
    void placeholderTokensInsertWorkingExamples() throws Exception {
        FxTestSupport.run(() -> {
            String[][] examples = {{"{n}", "{3}"}, {"{n,}", "{3,}"}, {"{n,m}", "{2,4}"}, {"\\Q...\\E", "\\Q.\\E"}};
            for (String[] example : examples) {
                pattern.setText("");
                openReference();
                token(example[0]).fire();
                assertEquals(example[1], pattern.getText(), example[0]);
                assertSame(workspace, shell.getCenter());
            }
            return null;
        });
    }

    /** Search rebuilds the cards; rebuilt tokens must retain their actions and examples. */
    @Test
    void filteredTokensStillInsert() throws Exception {
        FxTestSupport.run(() -> {
            pattern.setText("a");
            openReference();
            ((TextField) shell.lookup("#searchField")).setText("{n}");
            token("{n}").fire();
            assertEquals("a{3}", pattern.getText());
            return null;
        });
    }

    /** Real key events catch platform-specific button behavior and double insertion. */
    @Test
    void enterAndSpaceEachInsertExactlyOnce() throws Exception {
        FxTestSupport.run(() -> {
            pattern.setText("a");
            openReference();
            Button digit = token("\\d");
            digit.requestFocus();
            press(digit, KeyCode.ENTER);
            assertEquals("a\\d", pattern.getText());
            assertSame(workspace, shell.getCenter());
            openReference();
            digit = token("\\d");
            digit.requestFocus();
            press(digit, KeyCode.SPACE);
            assertEquals("a\\d\\d", pattern.getText());
            assertSame(workspace, shell.getCenter());
            return null;
        });
    }

    /**
     * Brings the window forward and waits until the pattern field has real focus.
     *
     * @throws Exception if focus is not granted or FX-thread work fails
     */
    private void focusPattern() throws Exception {
        CompletableFuture<Void> focused = new CompletableFuture<>();
        FxTestSupport.run(() -> {
            pattern.focusedProperty().addListener((obs, old, value) -> {
                if (value) focused.complete(null);
            });
            // Bring an opt-in desktop test window forward before requesting
            // input focus; background macOS windows can reject that request.
            stage.toFront();
            stage.requestFocus();
            pattern.requestFocus();
            if (pattern.isFocused()) focused.complete(null);
            return null;
        });
        focused.get(10, TimeUnit.SECONDS);
    }

    /**
     * Sends a complete key press and release through the button's event handlers.
     *
     * @param button the focused token button
     * @param code the activation key
     */
    private static void press(Button button, KeyCode code) {
        button.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
        button.fireEvent(new KeyEvent(KeyEvent.KEY_RELEASED, "", "", code, false, false, false, false));
    }

    /** Opens Reference after transferring focus as a mouse click would. */
    private void openReference() {
        // A real mouse press focuses the tab before its action detaches Workspace.
        tab("referenceTab").requestFocus();
        tab("referenceTab").fire();
    }

    /**
     * Finds one of the shell's navigation tabs.
     *
     * @param id the tab's FXML identifier
     * @return the navigation button
     */
    private Button tab(String id) {
        return (Button) shell.lookup("#" + id);
    }

    /**
     * Lays out the current results and finds a keyboard-accessible token button.
     *
     * @param text the displayed token text
     * @return the matching button
     * @throws AssertionError if the token is missing or is not a button
     */
    private Button token(String text) {
        shell.applyCss();
        shell.layout();
        Node node = shell.lookupAll(".reference-token").stream()
                .filter(item -> item instanceof javafx.scene.control.Labeled label
                        && label.getText().equals(text))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing token " + text));
        return assertInstanceOf(Button.class, node, "Tokens must be keyboard-accessible buttons");
    }
}
