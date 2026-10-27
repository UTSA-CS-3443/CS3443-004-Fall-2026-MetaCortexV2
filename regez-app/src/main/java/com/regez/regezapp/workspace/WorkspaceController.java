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
import com.regez.core.storage.StubSettings;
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
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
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
    private final Settings settings = new StubSettings();
    private final PauseTransition debounce = new PauseTransition(DEBOUNCE_DELAY);
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "regez-match");
        t.setDaemon(true);
        return t;
    });

    private final Map<ToggleButton, Integer> flagButtons = new LinkedHashMap<>();
    private AtomicBoolean cancelFlag = new AtomicBoolean();
    private String textContent = "";
    private int lastCursorPosition = -1;

    @FXML
    private void initialize() {
        flagButtons.put(flagI, Pattern.CASE_INSENSITIVE);
        flagButtons.put(flagM, Pattern.MULTILINE);
        flagButtons.put(flagS, Pattern.DOTALL);
        flagButtons.put(flagX, Pattern.COMMENTS);

        restoreFlags();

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

    private void scheduleMatch() {
        debounce.playFromStart();
    }

    private void runMatch() {
        String regex = patternInput.getText();
        int flags = currentFlagBitmask();
        String text = textContent;

        cancelFlag.set(true);
        cancelFlag = new AtomicBoolean();
        AtomicBoolean currentCancel = cancelFlag;

        executor.submit(() -> {
            MatchServiceResult result = matchService.findMatches(regex, text, flags, currentCancel);
            Platform.runLater(() -> {
                if (!currentCancel.get()) {
                    displayResult(regex, result);
                }
            });
        });
    }

    private void displayResult(String regex, MatchServiceResult result) {
        summaryLabel.setVisible(false);
        summaryLabel.setManaged(false);
        errorBox.setVisible(false);
        errorBox.setManaged(false);
        caretLabel.setVisible(false);
        caretLabel.setManaged(false);
        patternFrame.pseudoClassStateChanged(ERROR_CLASS, false);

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

    private void showError(String description, int index) {
        patternFrame.pseudoClassStateChanged(ERROR_CLASS, true);

        if (index >= 0) {
            errorLabel.setText(description + " (position " + index + ")");
            caretLabel.setText("Position " + index + " in pattern");
            caretLabel.setVisible(true);
            caretLabel.setManaged(true);
        } else {
            errorLabel.setText(description);
        }

        errorBox.setVisible(true);
        errorBox.setManaged(true);
    }

    private int currentFlagBitmask() {
        int mask = 0;
        for (Map.Entry<ToggleButton, Integer> entry : flagButtons.entrySet()) {
            if (entry.getKey().isSelected()) {
                mask |= entry.getValue();
            }
        }
        return mask;
    }

    private void restoreFlags() {
        int saved = settings.getLastFlags();
        for (Map.Entry<ToggleButton, Integer> entry : flagButtons.entrySet()) {
            entry.getKey().setSelected((saved & entry.getValue()) != 0);
        }
    }

    private void saveFlags() {
        settings.setLastFlags(currentFlagBitmask());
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
    }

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
