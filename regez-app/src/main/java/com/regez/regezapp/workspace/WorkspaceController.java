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
import java.util.regex.PatternSyntaxException;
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
 * Controls the Workspace screen's pattern input, flags,
 * debounce, match summary, errors, and regex warnings.
 *
 * W-5: Displays timeout and too-complex warnings from
 * the core matching engine without blocking JavaFX.
 */
public class WorkspaceController implements WorkspaceContract {

    private static final Duration DEBOUNCE_DELAY = Duration.millis(150);

    private static final PseudoClass ERROR_CLASS = PseudoClass.getPseudoClass("error");

    private static final PseudoClass WARNING_CLASS = PseudoClass.getPseudoClass("warning");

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
        Thread thread = new Thread(r, "regez-match");
        thread.setDaemon(true);
        return thread;
    });

    private final Map<ToggleButton, Integer> flagButtons = new LinkedHashMap<>();

    private Settings settings;

    private volatile AtomicBoolean cancelFlag = new AtomicBoolean();

    private volatile String textContent = "";

    private int lastCursorPosition = -1;

    /**
     * Provide the settings implementation used to
     * persist the selected regex flags.
     *
     * @param settings the settings store used to persist regex flags
     */
    public void setSettings(Settings settings) {
        this.settings = settings;
        restoreFlags();
    }

    /**
     * Initialize Workspace controls and listeners.
     */
    @FXML
    private void initialize() {
        flagButtons.put(flagI, Pattern.CASE_INSENSITIVE);
        flagButtons.put(flagM, Pattern.MULTILINE);
        flagButtons.put(flagS, Pattern.DOTALL);
        flagButtons.put(flagX, Pattern.COMMENTS);

        debounce.setOnFinished(event -> runMatch());

        patternInput.textProperty().addListener((observable, oldValue, newValue) -> scheduleMatch());

        patternInput
                .caretPositionProperty()
                .addListener((observable, oldValue, newValue) -> lastCursorPosition = newValue.intValue());

        for (ToggleButton toggle : flagButtons.keySet()) {
            toggle.selectedProperty().addListener((observable, oldValue, newValue) -> {
                saveFlags();
                scheduleMatch();
            });
        }
    }

    /**
     * Schedule a new matching operation.
     *
     * Cancel the previous operation immediately
     * so outdated results cannot appear.
     */
    private void scheduleMatch() {
        cancelFlag.set(true);
        debounce.playFromStart();
    }

    /**
     * Run regex matching on a background thread.
     *
     * W-5:
     * - Uses the cancellable MatchService overload.
     * - Keeps regex work off the JavaFX thread.
     * - Prevents outdated results from being displayed.
     */
    private void runMatch() {
        String regex = patternInput.getText();
        int flags = currentFlagBitmask();
        String text = textContent;

        AtomicBoolean currentCancel = new AtomicBoolean();
        cancelFlag = currentCancel;

        executor.submit(() -> {
            try {
                Pattern compiledPattern = matchService.compilePattern(regex, flags);

                MatchServiceResult result = matchService.findMatches(compiledPattern, text, currentCancel);

                Platform.runLater(() -> {
                    if (!currentCancel.get()) {
                        displayResult(regex, result);
                    }
                });

            } catch (PatternSyntaxException exception) {
                Platform.runLater(() -> {
                    if (!currentCancel.get()) {
                        clearState();
                        showError(exception.getDescription(), exception.getIndex());
                    }
                });

            } catch (Exception exception) {
                exception.printStackTrace();

                Platform.runLater(() -> {
                    if (!currentCancel.get()) {
                        clearState();
                        showError("Unexpected error: " + exception.getMessage(), -1);
                    }
                });
            }
        });
    }

    /**
     * Clear previous match results, errors,
     * and warnings.
     */
    private void clearState() {
        summaryLabel.setVisible(false);
        summaryLabel.setManaged(false);

        errorBox.setVisible(false);
        errorBox.setManaged(false);

        caretLabel.setVisible(false);
        caretLabel.setManaged(false);

        patternFrame.pseudoClassStateChanged(ERROR_CLASS, false);

        patternFrame.pseudoClassStateChanged(WARNING_CLASS, false);

        errorBox.pseudoClassStateChanged(WARNING_CLASS, false);
    }

    /**
     * Display a completed matching result.
     *
     * Cancelled results are ignored.
     * Syntax errors, warnings, and successful
     * results are handled separately.
     *
     * @param regex regex pattern used for this matching operation
     * @param result matching result to display
     */
    private void displayResult(String regex, MatchServiceResult result) {

        if (result.isCancelled()) {
            return;
        }

        clearState();

        if (regex == null || regex.isEmpty()) {
            return;
        }

        if (result.isError()) {
            showError(result.getErrorDescription(), result.getErrorIndex());

        } else if (result.hasWarning()) {
            showWarning(result.getWarning());

        } else if (result.isSuccess()) {
            showSummary(result.getTotalCount());
        }
    }

    /**
     * Display the number of successful matches.
     *
     * @param count total number of matches found
     */
    private void showSummary(long count) {
        String message = count == 1 ? "1 match" : count + " matches";

        summaryLabel.setText(message);
        summaryLabel.setVisible(true);
        summaryLabel.setManaged(true);
    }

    /**
     * W-5: Display timeout and too-complex warnings.
     *
     * The warning text comes directly from MatchService.
     * Warnings are not treated as regex syntax errors.
     *
     * @param warning warning text supplied by the matching service
     */
    private void showWarning(String warning) {
        if (warning == null || warning.isBlank()) {
            return;
        }

        errorLabel.setText(warning);
        errorLabel.setWrapText(true);

        patternFrame.pseudoClassStateChanged(ERROR_CLASS, false);

        patternFrame.pseudoClassStateChanged(WARNING_CLASS, true);

        errorBox.pseudoClassStateChanged(WARNING_CLASS, true);

        caretLabel.setVisible(false);
        caretLabel.setManaged(false);

        errorBox.setVisible(true);
        errorBox.setManaged(true);
    }

    /**
     * Display a regex syntax error and optionally
     * show the position of the invalid character.
     *
     * @param description description of the syntax error
     * @param index index of the invalid character, or a negative value if unknown
     */
    private void showError(String description, int index) {

        patternFrame.pseudoClassStateChanged(WARNING_CLASS, false);

        errorBox.pseudoClassStateChanged(WARNING_CLASS, false);

        patternFrame.pseudoClassStateChanged(ERROR_CLASS, true);

        errorLabel.setText(description);

        if (index >= 0) {
            positionCaret(index);
        }

        errorBox.setVisible(true);
        errorBox.setManaged(true);
    }

    /**
     * Position the syntax error caret below
     * the invalid pattern character.
     *
     * @param index character index at which to position the caret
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
     * Build the bitmask for selected regex flags.
     *
     * @return bitmask representing the selected regex flags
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

    /**
     * Restore saved regex flags.
     */
    private void restoreFlags() {
        if (settings == null) {
            return;
        }

        try {
            int saved = settings.getLastFlags();

            for (Map.Entry<ToggleButton, Integer> entry : flagButtons.entrySet()) {

                entry.getKey().setSelected((saved & entry.getValue()) != 0);
            }

        } catch (RuntimeException exception) {
            System.err.println("Could not restore flags: " + exception.getMessage());
        }
    }

    /**
     * Save the selected regex flags.
     */
    private void saveFlags() {
        if (settings == null) {
            return;
        }

        try {
            settings.setLastFlags(currentFlagBitmask());

        } catch (RuntimeException exception) {
            System.err.println("Could not save flags: " + exception.getMessage());
        }
    }

    /**
     * Update the text content being searched.
     *
     * @param text text to search, or null to clear the content
     */
    public void setTextContent(String text) {
        textContent = text != null ? text : "";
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

        int position = lastCursorPosition >= 0 ? lastCursorPosition : patternInput.getLength();

        patternInput.insertText(position, token);

        lastCursorPosition = position + token.length();
    }

    /**
     * Apply regex flags from their string names.
     *
     * @param flags set of regex flag names, or null to leave the flags unchanged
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
