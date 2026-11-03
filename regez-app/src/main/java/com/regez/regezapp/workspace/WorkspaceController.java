/* *************************************************
 *  Purpose: Controls the Workspace screen's pattern
 *           input, flag toggles, debounce, match
 *           summary, and error display. Implements
 *           WorkspaceContract so other screens can
 *           push work into the Workspace.
 ************************************************* */

package com.regez.regezapp.workspace;

import com.regez.core.matching.MatchService;
import com.regez.core.matching.MatchServiceResult;
import com.regez.core.storage.Settings;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.util.Duration;

/**
 * Workspace screen controller. Owns the pattern input, flag
 * toggles, 150 ms debounce, match summary, and error display.
 * Implements WorkspaceContract for cross-screen integration.
 */
public class WorkspaceController implements WorkspaceContract {

    private static final Duration DEBOUNCE_DELAY = Duration.millis(150);
    private static final PseudoClass ERROR_CLASS = PseudoClass.getPseudoClass("error");

    @FXML
    private HBox patternFrame;

    @FXML
    private TextField patternInput;

    @FXML
    private ToggleButton flagI;

    @FXML
    private ToggleButton flagM;

    @FXML
    private ToggleButton flagS;

    @FXML
    private ToggleButton flagX;

    @FXML
    private Label summaryLabel;

    @FXML
    private HBox errorBox;

    @FXML
    private Label errorLabel;

    @FXML
    private Label caretLabel;

    private final MatchService matchService = new MatchService();
    private final PauseTransition debounce = new PauseTransition(DEBOUNCE_DELAY);
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "regez-match");
        t.setDaemon(true);
        return t;
    });

    private final Map<ToggleButton, Integer> flagButtons = new LinkedHashMap<>();
    private Settings settings;
    private volatile AtomicBoolean cancelFlag = new AtomicBoolean();
    private volatile String textContent = "";
    private int lastCursorPosition = -1;

    /**
     * Provide the Settings implementation used to persist flags.
     * Must be called before the controller is displayed.
     *
     * @param settings the settings store to use
     */
    public void setSettings(Settings settings) {
        this.settings = settings;
        restoreFlags();
    }

    /**
     * Wire FXML bindings and configure the debounce listener chain.
     * Flag restore is deferred until setSettings is called.
     */
    @FXML
    private void initialize() {
        flagButtons.put(flagI, Pattern.CASE_INSENSITIVE);
        flagButtons.put(flagM, Pattern.MULTILINE);
        flagButtons.put(flagS, Pattern.DOTALL);
        flagButtons.put(flagX, Pattern.COMMENTS);

        debounce.setOnFinished(e -> runMatch());
        patternInput.textProperty().addListener((obs, old, val) -> scheduleMatch());
        patternInput.caretPositionProperty().addListener((obs, old, val) -> lastCursorPosition = val.intValue());

        for (ToggleButton toggle : flagButtons.keySet()) {
            toggle.selectedProperty().addListener((obs, old, val) -> {
                saveFlags();
                scheduleMatch();
            });
        }
    }

    /** Restart the debounce timer so runMatch fires after the delay. */
    private void scheduleMatch() {
        debounce.playFromStart();
    }

    /**
     * Cancel any in-flight match and submit a new one on
     * the background executor. Results are posted back to
     * the FX thread via Platform.runLater.
     */
    private void runMatch() {
        String regex = patternInput.getText();
        int flags = currentFlagBitmask();
        String text = textContent;

        cancelFlag.set(true);
        cancelFlag = new AtomicBoolean();
        AtomicBoolean currentCancel = cancelFlag;

        executor.submit(() -> {
            try {
                Pattern pattern = Pattern.compile(regex, flags);
                MatchServiceResult result = matchService.findMatches(pattern, text, currentCancel);
                Platform.runLater(() -> {
                    if (!currentCancel.get()) {
                        displayResult(regex, result);
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
                Platform.runLater(() -> {
                    if (!currentCancel.get()) {
                        clearState();
                        showError("Unexpected error: " + e, -1);
                    }
                });
            }
        });
    }

    /**
     * Hide summary, error, and caret displays and remove the
     * error pseudo-class from the pattern frame.
     */
    private void clearState() {
        summaryLabel.setVisible(false);
        summaryLabel.setManaged(false);
        errorBox.setVisible(false);
        errorBox.setManaged(false);
        caretLabel.setVisible(false);
        caretLabel.setManaged(false);
        patternFrame.pseudoClassStateChanged(ERROR_CLASS, false);
    }

    /**
     * Route a match result to the appropriate UI display.
     * Priority: error > warning > success. Empty regex clears all.
     *
     * @param regex  the pattern that produced the result
     * @param result the result from MatchService
     */
    private void displayResult(String regex, MatchServiceResult result) {
        clearState();

        if (regex == null || regex.isEmpty()) {
            return;
        }

        if (result.isError()) {
            showError(result.getErrorDescription(), result.getErrorIndex());
        } else if (result.hasWarning()) {
            showError(result.getWarning(), -1);
        } else if (result.isSuccess()) {
            showSummary(result.getTotalCount());
        }
    }

    /**
     * Display the match count summary label.
     *
     * @param count number of matches found
     */
    private void showSummary(long count) {
        String text;
        if (count == 1) {
            text = "1 match";
        } else {
            text = count + " matches";
        }
        summaryLabel.setText(text);
        summaryLabel.setVisible(true);
        summaryLabel.setManaged(true);
    }

    /**
     * Display the error box with description and optional caret position.
     * When index is non-negative, a ^ marker appears below the pattern
     * frame aligned to the error character in the pattern text.
     *
     * @param description error message text
     * @param index       error position in the pattern, or -1 if none
     */
    private void showError(String description, int index) {
        patternFrame.pseudoClassStateChanged(ERROR_CLASS, true);
        errorLabel.setText(description);

        if (index >= 0) {
            positionCaret(index);
        }

        errorBox.setVisible(true);
        errorBox.setManaged(true);
    }

    /**
     * Position the caret label so the ^ character sits directly
     * below the error character in the pattern input field.
     *
     * @param index the character index in the pattern
     */
    private void positionCaret(int index) {
        String prefix = patternInput
                .getText()
                .substring(0, Math.min(index, patternInput.getText().length()));
        Font font = patternInput.getFont();
        Text measure = new Text(prefix);
        measure.setFont(font);
        double textOffset = measure.getLayoutBounds().getWidth();

        Bounds inputInSection = patternInput.localToScene(patternInput.getBoundsInLocal());
        Bounds sectionInScene =
                caretLabel.getParent().localToScene(caretLabel.getParent().getBoundsInLocal());
        double leftPad = (inputInSection.getMinX() - sectionInScene.getMinX())
                + patternInput.getPadding().getLeft()
                + textOffset;

        caretLabel.setText("^");
        caretLabel.setPadding(new Insets(0, 0, 0, leftPad));
        caretLabel.setVisible(true);
        caretLabel.setManaged(true);
    }

    /**
     * Build a Pattern bitmask from the currently selected toggle buttons.
     *
     * @return bitwise OR of the selected flag constants
     */
    private int currentFlagBitmask() {
        int mask = 0;
        for (Map.Entry<ToggleButton, Integer> entry : flagButtons.entrySet()) {
            if (entry.getKey().isSelected()) {
                mask |= entry.getValue();
            }
        }
        return mask;
    }

    /** Restore flag toggle state from persisted settings. */
    private void restoreFlags() {
        if (settings == null) {
            return;
        }
        try {
            int saved = settings.getLastFlags();
            for (Map.Entry<ToggleButton, Integer> entry : flagButtons.entrySet()) {
                entry.getKey().setSelected((saved & entry.getValue()) != 0);
            }
        } catch (RuntimeException e) {
            System.err.println("Could not restore flags: " + e.getMessage());
        }
    }

    /** Persist the current flag toggle state to settings. */
    private void saveFlags() {
        if (settings == null) {
            return;
        }
        try {
            settings.setLastFlags(currentFlagBitmask());
        } catch (RuntimeException e) {
            System.err.println("Could not save flags: " + e.getMessage());
        }
    }

    /**
     * Sets the text content to match against. Called by the
     * text view (W-2) or folder scanner (W-3) when content changes.
     *
     * @param text the text content to search
     */
    public void setTextContent(String text) {
        this.textContent = text != null ? text : "";
        scheduleMatch();
    }

    @Override
    public boolean hasUnsavedWork() {
        String pattern = patternInput.getText();
        return (pattern != null && !pattern.isEmpty()) || !textContent.isEmpty();
    }

    @Override
    public void loadPattern(String name, String pattern, Set<String> flags) {
        patternInput.setText(pattern != null ? pattern : "");
        applyStringFlags(flags);
    }

    @Override
    public void loadExercise(String pattern, List<String> testStrings) {
        patternInput.setText(pattern != null ? pattern : "");
        if (testStrings != null) {
            setTextContent(String.join("\n", testStrings));
        }
    }

    @Override
    public void insertToken(String token) {
        if (token == null || token.isEmpty()) {
            return;
        }
        int pos = lastCursorPosition >= 0 ? lastCursorPosition : patternInput.getLength();
        patternInput.insertText(pos, token);
        lastCursorPosition = pos + token.length();
    }

    /**
     * Set toggle button state from a set of flag characters.
     *
     * @param flags flag characters to enable (e.g. {"i", "m"})
     */
    private void applyStringFlags(Set<String> flags) {
        if (flags == null) {
            return;
        }
        int bitmask = RegexFlags.toBitmask(flags);
        for (Map.Entry<ToggleButton, Integer> entry : flagButtons.entrySet()) {
            entry.getKey().setSelected((bitmask & entry.getValue()) != 0);
        }
    }
}
