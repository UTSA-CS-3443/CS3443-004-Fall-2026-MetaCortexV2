/* *************************************************
 *  Purpose: Controls the Workspace screen's Text and
 *           Folder toggle, Text mode content view with
 *           match highlights and selection, "Open
 *           file", Folder mode pane and file view,
 *           pattern input, flag toggles, debounce,
 *           match summary, error display, and "Save
 *           pattern".
 *           Implements WorkspaceContract so other
 *           screens can push work into the Workspace.
 ************************************************* */

package com.regez.regezapp.workspace;

import com.regez.core.io.FileReadErrorKind;
import com.regez.core.io.FileReadResult;
import com.regez.core.io.FileReader;
import com.regez.core.matching.MatchPositions;
import com.regez.core.matching.MatchService;
import com.regez.core.matching.MatchServiceResult;
import com.regez.core.matching.RegexFlags;
import com.regez.core.storage.PatternStore;
import com.regez.core.storage.SavedPattern;
import com.regez.core.storage.Settings;
import com.regez.regezapp.workspace.folder.FileViewPane;
import com.regez.regezapp.workspace.folder.FolderModePane;
import com.regez.regezapp.workspace.matches.MatchList;
import com.regez.regezapp.workspace.matches.MatchListBuilder;
import com.regez.regezapp.workspace.matches.MatchRow;
import com.regez.regezapp.workspace.matches.MatchesPanel;
import java.io.File;
import java.io.UncheckedIOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.IndexRange;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.util.Duration;
import org.fxmisc.flowless.VirtualizedScrollPane;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.LineNumberFactory;
import org.fxmisc.richtext.model.ReadOnlyStyledDocument;
import org.fxmisc.richtext.model.StyleSpans;
import org.fxmisc.richtext.model.StyleSpansBuilder;
import org.fxmisc.richtext.model.StyledDocument;
import org.fxmisc.richtext.model.TwoDimensional.Bias;

/**
 * Workspace screen controller. Owns the source toggle, the Text mode
 * content view, the pattern input, flag toggles, 150 ms debounce,
 * match summary, and error display. Implements WorkspaceContract for
 * cross-screen integration.
 */
public class WorkspaceController implements WorkspaceContract {

    private static final Logger LOG = System.getLogger(WorkspaceController.class.getName());
    private static final Duration DEBOUNCE_DELAY = Duration.millis(150);
    private static final PseudoClass ERROR_CLASS = PseudoClass.getPseudoClass("error");
    private static final PseudoClass WARNING_CLASS = PseudoClass.getPseudoClass("warning");

    /** Tooltip on "Save pattern" when the shell has no pattern store. */
    static final String SAVE_UNAVAILABLE_TOOLTIP = "Saved patterns could not be loaded, so saving is unavailable. "
            + "Check that the RegEz storage folder can be read and written.";

    private static final String SAVE_FAILED_MESSAGE = "The pattern could not be saved. Please try again.";

    /** Paragraphs styled above and below the visible ones (WS-33). */
    private static final int HIGHLIGHT_BUFFER_PARAGRAPHS = 50;

    /**
     * How close the viewport may get to the edge of the highlighted
     * window before it is restyled. Smaller than the buffer, so a
     * refresh happens before unstyled lines scroll into view.
     */
    private static final int HIGHLIGHT_MARGIN_PARAGRAPHS = 10;

    /** Paragraphs treated as visible before the content view is laid out. */
    private static final int FALLBACK_VISIBLE_PARAGRAPHS = 60;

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

    @FXML
    private ToggleGroup sourceToggleGroup;

    @FXML
    private ToggleButton textModeButton;

    @FXML
    private Button openFileButton;

    @FXML
    private Label fileMessage;

    @FXML
    private StackPane contentHolder;

    @FXML
    private VBox sourceColumn;

    @FXML
    private StackPane folderContent;

    @FXML
    private VBox matchesColumn;

    @FXML
    private StackPane savePatternHolder;

    @FXML
    private Button savePatternButton;

    /** Saves into the shell's single store; null when it could not be opened. */
    private PatternSaver patternSaver;

    /** Holder tooltip explaining why "Save pattern" is disabled. */
    private final Tooltip saveUnavailableTooltip = new Tooltip(SAVE_UNAVAILABLE_TOOLTIP);

    /**
     * Name of the saved entry the Workspace is linked to, set by Welcome
     * "Edit" (loadPattern) and by saving, or null when not linked.
     */
    private String linkedPatternName;

    /**
     * The pattern and flags of the last match result shown, and whether
     * MatchService found a syntax error in them. "Save pattern" reads
     * these instead of compiling on the FX thread. lastCheckedPattern is
     * null until the first result arrives. FX thread only.
     */
    private String lastCheckedPattern;

    private int lastCheckedFlags;
    private boolean lastCheckedHasError;

    /**
     * Cancel flag of the compile check that "Save pattern" is waiting on,
     * because it was pressed before the debounced match ran; null when
     * no save is waiting. Each check has its own flag, so a check that
     * finishes after a newer one started is ignored. scheduleMatch
     * cancels it, so a pattern edit drops the pending save instead of
     * opening the dialog for a pattern the user did not save.
     * FX thread only.
     */
    private AtomicBoolean pendingSaveCheck;

    /** Text mode content view (WS-2, WS-23). */
    private CodeArea codeArea;

    /** Scroll wrapper around codeArea; carries the content-area style. */
    private VirtualizedScrollPane<CodeArea> codeScroll;

    /** Layer above codeScroll that draws zero-length match markers (WS-16). */
    private EmptyMatchOverlay emptyMatchOverlay;

    private final MatchService matchService = new MatchService();
    private final PauseTransition debounce = new PauseTransition(DEBOUNCE_DELAY);
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "regez-match");
        t.setDaemon(true);
        return t;
    });

    /**
     * Reads files for "Open file" off the FX thread. Separate from the
     * match executor so opening a file never waits behind a slow
     * pattern, which can run for up to 2 s before timing out.
     */
    private final ExecutorService fileExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "regez-file");
        t.setDaemon(true);
        return t;
    });

    /**
     * Runs the compile-only check "Save pattern" waits on when the last
     * match result is out of date. Separate from the match executor so
     * Save never waits behind a slow pattern's match, which can run for
     * up to 2 s before timing out.
     */
    private final ExecutorService saveCheckExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "regez-save-check");
        t.setDaemon(true);
        return t;
    });

    private final FileReader fileReader = new FileReader();

    /**
     * Folder of the last file opened, so the chooser starts there next
     * time. Kept for this session only; Settings stores only the Folder
     * mode chooser's folder.
     */
    private File lastOpenDirectory;

    private final Map<ToggleButton, Integer> flagButtons = new LinkedHashMap<>();
    private Settings settings;
    private volatile AtomicBoolean cancelFlag = new AtomicBoolean();
    private volatile String textContent = "";

    /**
     * Counts text edits. A match result is shown only if no edit happened
     * since its match started, so highlights never land on shifted text.
     * Read and written on the FX thread only.
     */
    private long textVersion;

    /** Folder mode: the scan tree in the left column, and the file view in the center. */
    private final FolderModePane folderPane = new FolderModePane();

    private final FileViewPane fileView = new FileViewPane();
    private boolean folderMode;

    /** Right-column list of matches (WS-30 to WS-33). */
    private final MatchesPanel matchesPanel = new MatchesPanel();

    /**
     * Rows for each mode, kept apart so switching modes shows that mode's
     * last matches until its rematch arrives. textMatchList lines up row
     * for row with the first entries of currentMatches. FX thread only.
     */
    private MatchList textMatchList = MatchList.empty();

    private MatchList folderMatchList = MatchList.empty();

    /** Folder mode: the file whose text the file view shows, or null. */
    private Path shownFolderFile;

    /**
     * Folder mode: a chosen row whose file is still being opened; revealed
     * once the file view shows that file. Null when nothing is waiting.
     */
    private MatchRow pendingReveal;

    /** Folder-wide totals, e.g. "12 matches in 3 files", or null when there is nothing to report. */
    private String folderSummary;

    /**
     * Positions of every match from the last successful run, in text
     * order (Matcher.find() order), including matches past the 10,000
     * the matches list stores, so highlights never stop at the cap
     * (WS-21, WS-33). The first 10,000 line up index for index with the
     * stored list. Empty after an error, a warning, or an empty pattern.
     * The highlighter reads this. FX thread only.
     * Defined up here to initialize the object as empty and not as null.
     * This prevents errors where reads are run before first match result.
     */
    private MatchPositions currentMatches = MatchPositions.empty();

    /**
     * Color rotation number for each entry of currentMatches, counting
     * only highlighted (non-empty) matches; see
     * HighlightPlanner.colorOrdinals. Replaced with currentMatches.
     * FX thread only.
     */
    private int[] currentColorOrdinals = new int[0];

    /** The textVersion that currentMatches were found in. FX thread only. */
    private long matchesTextVersion;

    /**
     * Index into currentMatches of the selected match, or -1 for none.
     * Set by moving the caret into a match or by selectMatch(); reset
     * whenever a new match result arrives. FX thread only.
     */
    private int selectedMatchIndex = -1;

    /** Character range [styledFrom, styledTo) that may carry highlight styles. */
    private int styledFrom;

    private int styledTo;

    /** Paragraph range the current highlights cover, including the buffer. */
    private int windowFirstParagraph = -1;

    private int windowLastParagraph = -1;

    /** True while a viewport-driven refresh is waiting to run. */
    private boolean refreshQueued;

    private int lastCursorPosition = -1;

    /** Whether the current pattern has a cursor established by focus or focused editing. */
    private boolean patternInputWasFocused;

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
     * Provide the shell's single PatternStore and enable "Save pattern".
     * Never called when the store could not be opened, which leaves the
     * button disabled with a tooltip saying why.
     *
     * @param store the shared pattern store
     * @throws NullPointerException if store is null
     */
    public void setPatternStore(PatternStore store) {
        patternSaver = new PatternSaver(store);
        savePatternButton.setDisable(false);
        Tooltip.uninstall(savePatternHolder, saveUnavailableTooltip);
    }

    /**
     * Wire FXML bindings and configure the debounce listener chain.
     * Flag restore is deferred until setSettings is called.
     */
    @FXML
    private void initialize() {
        flagButtons.put(flagI, RegexFlags.CASE_INSENSITIVE);
        flagButtons.put(flagM, RegexFlags.MULTILINE);
        flagButtons.put(flagS, RegexFlags.DOTALL);
        flagButtons.put(flagX, RegexFlags.COMMENTS);

        debounce.setOnFinished(e -> runMatch());
        patternInput.textProperty().addListener((obs, old, val) -> scheduleMatch());
        patternInput.caretPositionProperty().addListener((obs, old, val) -> {
            // JavaFX resets selection to zero when another control gains focus.
            // Keep the learner's cursor instead of recording that focus-loss reset.
            if (patternInput.isFocused()) {
                patternInputWasFocused = true;
                lastCursorPosition = val.intValue();
            }
        });
        // A first click at position zero need not move the caret. Remember
        // that focus too, so Reference inserts there rather than at the end.
        patternInput.focusedProperty().addListener((obs, old, focused) -> {
            if (focused) {
                patternInputWasFocused = true;
                lastCursorPosition = patternInput.getCaretPosition();
            }
        });

        for (ToggleButton toggle : flagButtons.keySet()) {
            toggle.selectedProperty().addListener((obs, old, val) -> {
                saveFlags();
                scheduleMatch();
            });
        }

        initContentView();
        initFolderMode();
        initMatchesPanel();
        initSourceToggle();
        Tooltip.install(savePatternHolder, saveUnavailableTooltip);
    }

    /**
     * Ask for a name and save the current pattern and flags (WS-50).
     * Allowed even with a syntax error. Any save that would replace an
     * existing entry is confirmed first (WS-51). A successful save links
     * the Workspace to the saved entry; Welcome lists it the next time it
     * is shown (WS-52).
     *
     * Whether the pattern has a syntax error comes from the last match
     * result, so the Workspace does not compile the pattern on the FX
     * thread to find out. Saving itself still compiles it once on the FX
     * thread: the store builds a SavedPattern, which compiles the pattern
     * to record its error (regez-core, so the CI regex check does not
     * cover it). If the pattern or
     * flags changed since that result (Save pressed within the debounce,
     * or while a slow match is still running), a compile-only check runs
     * on its own executor, so Save never waits on a slow pattern, and its
     * result opens the dialog. Editing the pattern or flags while the
     * check runs drops the save.
     */
    @FXML
    private void savePattern() {
        if (patternSaver == null) {
            return;
        }
        String pattern = patternInput.getText();
        int flags = currentFlagBitmask();
        if (pattern.equals(lastCheckedPattern) && flags == lastCheckedFlags) {
            showSaveDialog(pattern, flags, lastCheckedHasError);
            return;
        }
        AtomicBoolean check = new AtomicBoolean();
        pendingSaveCheck = check;
        saveCheckExecutor.submit(() -> {
            boolean hasError;
            try {
                // Empty text: only whether the pattern compiles matters here.
                hasError = matchService
                        .findMatches(pattern, "", flags, check, false)
                        .isError();
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "Could not check pattern before saving", e);
                // Only affects the dialog's note; the saved entry records
                // its own compile error.
                hasError = false;
            }
            boolean finalHasError = hasError;
            Platform.runLater(() -> {
                // The pattern changed, or a newer Save replaced this check.
                if (pendingSaveCheck != check) {
                    return;
                }
                pendingSaveCheck = null;
                showSaveDialog(pattern, flags, finalHasError);
            });
        });
    }

    /**
     * Ask for a name and save the given pattern and flags. FX thread only.
     *
     * @param pattern        the pattern to save
     * @param flags          its Java Pattern flags
     * @param hasSyntaxError true if MatchService found a syntax error in it
     */
    private void showSaveDialog(String pattern, int flags, boolean hasSyntaxError) {
        String linked = patternSaver.exists(linkedPatternName) ? linkedPatternName : null;
        Optional<String> name = SavePatternDialog.show(ownerWindow(), linked, hasSyntaxError);
        if (name.isEmpty()) {
            return;
        }
        try {
            patternSaver
                    .save(name.get(), pattern, flags, hasSyntaxError, this::confirmOverwrite)
                    .map(SavedPattern::getName)
                    .ifPresent(saved -> linkedPatternName = saved);
        } catch (UncheckedIOException e) {
            LOG.log(Level.WARNING, "Could not save pattern " + name.get(), e);
            showSaveFailed();
        }
    }

    /**
     * Show the overwrite confirmation naming the saved pattern.
     *
     * @param prompt the pattern to replace and the text to show
     * @return true if the user chose "Overwrite"
     */
    private boolean confirmOverwrite(PatternSaver.OverwritePrompt prompt) {
        ButtonType overwrite = new ButtonType("Overwrite", ButtonData.OK_DONE);
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(ownerWindow());
        alert.setTitle("Overwrite saved pattern?");
        alert.setHeaderText(prompt.header());
        alert.setContentText(prompt.content());
        alert.getButtonTypes().setAll(overwrite, ButtonType.CANCEL);
        return alert.showAndWait().filter(response -> response == overwrite).isPresent();
    }

    /** Tell the user a save could not be written to disk. */
    private void showSaveFailed() {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(ownerWindow());
        alert.setTitle("Save failed");
        alert.setHeaderText(null);
        alert.setContentText(SAVE_FAILED_MESSAGE);
        alert.showAndWait();
    }

    /** @return the window the Workspace is shown in, for dialog modality */
    private Window ownerWindow() {
        return savePatternButton.getScene().getWindow();
    }

    /**
     * Build the Text mode CodeArea inside a VirtualizedScrollPane and
     * place it beneath the Folder mode placeholder in the content holder.
     * Built in code because FXML cannot express the generic scroll pane.
     * Every edit feeds the match debounce (WS-10). CodeArea's default
     * undo manager already tracks text only, so undo never reverts
     * highlights.
     */
    private void initContentView() {
        codeArea = createCodeArea();
        codeArea.setParagraphGraphicFactory(LineNumberFactory.get(codeArea));
        // Do not observe codeArea.textProperty(): that makes every restyle build
        // and compare the whole document, even though the text is unchanged (#91).
        codeArea.plainTextChanges().subscribe(change -> {
            // Edits move existing highlights, and inserted text is never
            // highlighted, so the styled range moves with the edit.
            HighlightPlanner.Range styled = HighlightPlanner.rangeAfterEdit(
                    new HighlightPlanner.Range(styledFrom, styledTo),
                    change.getPosition(),
                    change.getRemovalEnd(),
                    change.getNetLength());
            styledFrom = styled.start();
            styledTo = styled.end();
            setTextContent(codeArea.getText());
        });
        codeArea.getVisibleParagraphs().addListener((InvalidationListener) obs -> onViewportChanged());
        codeArea.caretPositionProperty().addListener((obs, old, val) -> onCaretMoved(val));

        codeScroll = new VirtualizedScrollPane<>(codeArea);
        codeScroll.getStyleClass().add("content-area");
        contentHolder.getChildren().add(0, codeScroll);

        // Stacked directly above the text and below the Folder mode file view.
        emptyMatchOverlay = new EmptyMatchOverlay(codeArea);
        contentHolder.getChildren().add(1, emptyMatchOverlay);
    }

    /**
     * Create the CodeArea, keeping inserted text unstyled (#91).
     * RichTextFX copies highlights with pasted and dragged text, which
     * would put them outside the tracked styled range. It also reports
     * no text change when text is replaced by identical text, so that
     * queues its own refresh to restore the highlights it removed.
     *
     * @return the new CodeArea
     */
    private CodeArea createCodeArea() {
        return new CodeArea() {
            @Override
            public void replace(
                    int start, int end, StyledDocument<Collection<String>, String, Collection<String>> replacement) {
                // Typing, paste, undo, and replaceText all pass through here.
                super.replace(
                        start,
                        end,
                        ReadOnlyStyledDocument.fromString(
                                replacement.getText(), List.of(), List.of(), getSegOps()));
                // Does nothing if the text changed, since a rematch is then pending.
                Platform.runLater(() -> refreshHighlights());
            }

            @Override
            public void moveSelectedText(int position) {
                IndexRange selection = getSelection();
                if (selection.getLength() == 0
                        || (position >= selection.getStart() && position <= selection.getEnd())) {
                    super.moveSelectedText(position);
                    return;
                }
                String moved = getSelectedText();
                int target = (position > selection.getEnd()) ? position - selection.getLength() : position;
                createMultiChange(2)
                        .deleteText(selection)
                        .insertTextAbsolutely(target, moved)
                        .commit();
                selectRange(target, target + moved.length());
            }
        };
    }

    /**
     * Add the Folder mode pane under the source toggle and its file view
     * to the content holder. Both stay hidden until Folder mode is chosen.
     */
    private void initFolderMode() {
        sourceColumn.getChildren().add(folderPane);
        VBox.setVgrow(folderPane, Priority.ALWAYS);
        folderContent.getChildren().add(fileView);
        folderPane.setOnFileSelected((path, content) -> {
            MatchRow reveal = pendingReveal;
            pendingReveal = null;
            if (path == null) {
                fileView.clear();
                shownFolderFile = null;
                return;
            }
            fileView.show(path, content);
            shownFolderFile = content.text() != null ? path : null;
            if (reveal != null && path.equals(shownFolderFile) && reveal.file().equals(path)) {
                fileView.reveal(reveal.start(), reveal.end());
            }
        });
        folderPane.setOnTotalsChanged(this::showFolderTotals);
        folderPane.setOnMatchesChanged(result -> {
            folderMatchList = result == null ? MatchList.empty() : MatchListBuilder.forFolder(result);
            // The marked match and any waiting one came from the old result.
            pendingReveal = null;
            fileView.clearReveal();
            if (folderMode) {
                matchesPanel.setMatches(folderMatchList);
            }
        });
    }

    /** Add the Matches panel under "Save pattern", filling the rest of the right column. */
    private void initMatchesPanel() {
        matchesColumn.getChildren().add(matchesPanel);
        VBox.setVgrow(matchesPanel, Priority.ALWAYS);
        matchesPanel.setOnRowChosen(this::onMatchRowChosen);
    }

    /**
     * Go to the match of a chosen row (WS-31). In Text mode this selects
     * it in the content view. In Folder mode it selects the row's file in
     * the tree, which opens it, and marks the match once the file is
     * shown; a file already shown is marked right away.
     *
     * @param row the chosen row
     */
    private void onMatchRowChosen(MatchRow row) {
        if (!folderMode) {
            if (row.file() == null && row.matchIndex() < currentMatches.size()) {
                selectMatch(row.matchIndex());
            }
            return;
        }
        if (row.file() == null) {
            return;
        }
        // Kept even when the file is shown already: if the tree had another
        // file loading, selecting this one reopens it and reveals again then.
        pendingReveal = row;
        if (!folderPane.selectFile(row.file())) {
            pendingReveal = null;
            return;
        }
        if (row.file().equals(shownFolderFile)) {
            fileView.reveal(row.start(), row.end());
        }
    }

    /**
     * Show the folder-wide match totals under the pattern, unless the
     * pattern is currently showing an error.
     *
     * @param totals e.g. "12 matches in 3 files", or null to hide
     */
    private void showFolderTotals(String totals) {
        folderSummary = totals;
        if (folderMode && !errorBox.isVisible()) {
            applyFolderSummary();
        }
    }

    private void applyFolderSummary() {
        if (folderSummary != null) {
            summaryLabel.setText(folderSummary);
        }
        setShown(summaryLabel, folderSummary != null);
    }

    /**
     * Keep exactly one of "Text" and "Folder" selected and show the
     * matching content when the selection changes (WS-1).
     */
    private void initSourceToggle() {
        sourceToggleGroup.selectedToggleProperty().addListener((obs, old, val) -> {
            if (val == null) {
                // Clicking the selected button would deselect it; keep a mode selected.
                old.setSelected(true);
                return;
            }
            applySourceMode();
        });
        applySourceMode();
    }

    /**
     * Show the Text mode content view and "Open file" button in Text
     * mode, or the Folder mode pane and file view in Folder mode.
     * Switching hides the other mode's view without clearing it (SH-4).
     * The folder pane has not been following the pattern while hidden;
     * the rematch scheduled here hands it the current one once
     * MatchService has checked it on the background executor.
     */
    private void applySourceMode() {
        boolean textMode = textModeButton.isSelected();
        setShown(codeScroll, textMode);
        setShown(emptyMatchOverlay, textMode);
        setShown(openFileButton, textMode);
        if (!textMode) {
            // The message is about Text mode's last open; drop it on leaving.
            setShown(fileMessage, false);
        }
        folderMode = !textMode;
        setShown(folderPane, folderMode);
        setShown(folderContent, folderMode);
        matchesPanel.setMatches(folderMode ? folderMatchList : textMatchList);
        scheduleMatch();
    }

    /**
     * Let the user pick a text file and load it into the Text mode box
     * (WS-2). The file is read off the FX thread; binary files, files
     * over 2 MB, and unreadable files leave the box unchanged and show
     * a message under the button. A loaded file replaces the box's
     * text as one edit, so Ctrl+Z brings the previous text back.
     */
    @FXML
    private void openFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Open text file");
        if (lastOpenDirectory != null && lastOpenDirectory.isDirectory()) {
            chooser.setInitialDirectory(lastOpenDirectory);
        }
        File file = chooser.showOpenDialog(openFileButton.getScene().getWindow());
        if (file == null) {
            return; // Cancelled
        }
        lastOpenDirectory = file.getParentFile();
        setShown(fileMessage, false);
        // Prevent a second open while this one is still reading.
        openFileButton.setDisable(true);

        fileExecutor.submit(() -> {
            FileReadResult result;
            try {
                result = fileReader.readFile(file.toPath());
            } catch (RuntimeException e) {
                // The user only sees "could not be read", so leave the
                // real cause in stderr for debugging.
                e.printStackTrace();
                // A fixed message: error() rejects a blank one, and the
                // message shown comes from the error kind anyway.
                result = FileReadResult.error("Unexpected error while reading the file");
            }
            FileReadResult finalResult = result;
            Platform.runLater(() -> showFileResult(file.getName(), finalResult));
        });
    }

    /**
     * Put a read file into the Text mode box, or explain why it could
     * not be opened. FX thread only.
     *
     * @param fileName the file's name, for the message
     * @param result   what FileReader returned
     */
    private void showFileResult(String fileName, FileReadResult result) {
        openFileButton.setDisable(false);
        if (result.isError()) {
            fileMessage.setText(fileErrorMessage(fileName, result.getErrorKind()));
            setShown(fileMessage, true);
            return;
        }
        codeArea.replaceText(result.getContent());
        codeArea.moveTo(0);
        codeArea.showParagraphAtTop(0);
        codeArea.requestFocus();
    }

    /**
     * The message shown under "Open file" when a file is rejected.
     *
     * @param fileName the file's name
     * @param kind     why FileReader rejected it
     * @return a sentence naming the file and the reason
     */
    static String fileErrorMessage(String fileName, FileReadErrorKind kind) {
        String quoted = "“" + fileName + "”";
        return switch (kind) {
            case BINARY -> quoted + " looks like a binary file, so it cannot be opened as text.";
            case OVER_SIZE_LIMIT -> quoted + " is larger than 2 MB, the most Text mode can open.";
            case NOT_FOUND -> quoted + " could not be found.";
            case IO_ERROR -> quoted + " could not be read.";
        };
    }

    /**
     * Show or hide a node and remove it from layout when hidden.
     *
     * @param node  the node to update
     * @param shown true to show the node
     */
    private static void setShown(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }

    /**
     * Restart the debounce timer so runMatch fires after the delay, and
     * drop any save waiting on a check of the old pattern.
     */
    private void scheduleMatch() {
        cancelFlag.set(true);
        if (pendingSaveCheck != null) {
            pendingSaveCheck.set(true);
            pendingSaveCheck = null;
        }
        debounce.playFromStart();
    }

    /**
     * Cancel any in-flight match and submit a new one on
     * the background executor. MatchService compiles the
     * pattern there, so no regex work runs on the FX thread;
     * a syntax error comes back as an error result carrying
     * Java's description and position (WS-13). Results are
     * posted back to the FX thread via Platform.runLater.
     */
    private void runMatch() {
        String regex = patternInput.getText();
        int flags = currentFlagBitmask();
        boolean inFolderMode = folderMode;
        // Folder mode only needs the pattern checked here; matching against
        // the files is the folder pane's job.
        String text = inFolderMode ? "" : textContent;
        long version = textVersion;

        cancelFlag.set(true);
        cancelFlag = new AtomicBoolean();
        AtomicBoolean currentCancel = cancelFlag;

        executor.submit(() -> {
            MatchServiceResult result;
            MatchList builtRows;
            boolean failed = false;
            try {
                // Record every match's position so highlights cover matches
                // past the 10,000 the list stores (WS-21, WS-33).
                result = matchService.findMatches(regex, text, flags, currentCancel, true);
                // Build the Text mode rows here too, off the FX thread and
                // inside the try, so a failure reaches the UI as an error
                // instead of being lost in the unread Future. Folder mode
                // rows come from the folder pane's own match result.
                builtRows = inFolderMode ? null : MatchListBuilder.forText(result, text);
            } catch (RuntimeException e) {
                e.printStackTrace();
                result = MatchServiceResult.error("Unexpected error: " + e.getMessage(), -1);
                builtRows = inFolderMode ? null : MatchList.empty();
                failed = true;
            }
            MatchServiceResult finalResult = result;
            MatchList rows = builtRows;
            // An error result from a failed match says nothing about the
            // pattern's syntax, so only a real compile error counts.
            boolean syntaxError = finalResult.isError() && !failed;
            boolean checked = !finalResult.isCancelled() && !failed;
            Platform.runLater(() -> {
                // Drop the result if the text was edited while it ran;
                // the rematch scheduled by that edit replaces it.
                if (currentCancel.get() || version != textVersion) {
                    return;
                }
                if (checked) {
                    // A timeout or too-complex warning still means the
                    // pattern compiled, so only an error counts here.
                    // After a failed match these stay as they were, so
                    // "Save pattern" checks the pattern itself.
                    lastCheckedPattern = regex;
                    lastCheckedFlags = flags;
                    lastCheckedHasError = syntaxError;
                }
                if (inFolderMode) {
                    // Reuse this run's syntax check: the folder pane gets an
                    // invalid pattern as empty, since the error is shown here.
                    // A pattern whose match failed for another reason is
                    // passed on, so the folder counts are not cleared.
                    folderPane.setPattern(syntaxError ? "" : regex, flags);
                }
                displayResult(regex, finalResult, rows);
            });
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
        patternFrame.pseudoClassStateChanged(WARNING_CLASS, false);
        errorBox.pseudoClassStateChanged(WARNING_CLASS, false);
    }

    /**
     * Route a match result to the appropriate UI display.
     * Priority: error > warning > success. Empty regex clears all.
     *
     * @param regex  the pattern that produced the result
     * @param result the result from MatchService
     * @param rows   Text mode rows built from result, or null for a
     *               Folder mode result, whose rows come from the folder pane
     */
    private void displayResult(String regex, MatchServiceResult result, MatchList rows) {
        if (result.isCancelled()) {
            return;
        }
        if (rows != null) {
            textMatchList = rows;
            if (!folderMode) {
                matchesPanel.setMatches(rows);
            }
        }

        clearState();
        currentMatches = MatchPositions.empty();
        currentColorOrdinals = new int[0];
        // The old index points into the old list, so it means nothing now.
        selectedMatchIndex = -1;
        // Only called when the result belongs to the current text.
        matchesTextVersion = textVersion;

        if (regex != null && !regex.isEmpty()) {
            if (result.isError()) {
                showError(result.getErrorDescription(), result.getErrorIndex());
            } else if (result.hasWarning()) {
                showWarning(result.getWarning());
            } else if (result.isSuccess()) {
                currentMatches = result.getAllPositions();
                currentColorOrdinals = HighlightPlanner.colorOrdinals(currentMatches);
                if (folderMode) {
                    applyFolderSummary();
                } else {
                    showSummary(result.getTotalCount());
                }
            }
        }

        // Errors, warnings, and an empty pattern clear the highlights (WS-13, WS-14).
        refreshHighlights();
    }

    /**
     * Select a match, move the caret to its start, and scroll it into
     * view if it is off screen (WS-21, WS-31). The Matches panel (W-4)
     * calls this when a row is clicked. Does nothing while the text has
     * been edited since the last match result, because the stored
     * offsets may no longer fit the text; the pending rematch replaces
     * them within moments.
     *
     * @param index index into the current matches, or -1 to clear the
     *              selection. Indexes below 10,000 are also rows of the
     *              stored matches list; higher ones exist only as
     *              highlights past the list cap.
     * @throws IllegalArgumentException if index is not -1 and not a
     *         valid match index
     */
    public void selectMatch(int index) {
        if (index < -1 || index >= currentMatches.size()) {
            throw new IllegalArgumentException(
                    "Match index " + index + " is out of range for " + currentMatches.size() + " matches");
        }
        if (matchesTextVersion != textVersion) {
            return;
        }
        if (index >= 0) {
            int start = currentMatches.getStart(index);
            // Moving the caret fires onCaretMoved, which picks the match
            // under the caret. Set the index afterwards so a zero-length
            // match stays selected rather than a neighbor ending there.
            codeArea.moveTo(start);
            scrollIntoView(codeArea.offsetToPosition(start, Bias.Forward).getMajor());
        }
        setSelectedMatchIndex(index);
    }

    /**
     * Select the match under the caret, or none if the caret is outside
     * every match (WS-21). Skipped while the stored matches belong to
     * older text, which also covers caret moves caused by typing.
     *
     * @param position the new caret offset
     */
    private void onCaretMoved(int position) {
        if (matchesTextVersion != textVersion) {
            return;
        }
        setSelectedMatchIndex(HighlightPlanner.matchIndexAt(currentMatches, position));
    }

    /**
     * Change the selected match and restyle if it actually changed, so
     * caret moves inside one match cost nothing.
     *
     * @param index the new selected index, or -1 for none
     */
    private void setSelectedMatchIndex(int index) {
        if (index == selectedMatchIndex) {
            return;
        }
        selectedMatchIndex = index;
        refreshHighlights();
        if (!folderMode) {
            // Keep the list in step with the caret; matches past the list
            // cap have no row.
            matchesPanel.selectRow(index < matchesPanel.getMatches().size() ? index : -1);
        }
    }

    /**
     * Center a paragraph in the view unless it is already visible, so
     * selecting a match on screen does not jump the view.
     *
     * @param paragraph index of the paragraph to show
     */
    private void scrollIntoView(int paragraph) {
        int[] visible = visibleParagraphRange();
        if (visible == null || paragraph < visible[0] || paragraph > visible[1]) {
            codeArea.showParagraphAtCenter(paragraph);
        }
    }

    /**
     * Restyle the content view so the highlight window covers the
     * visible paragraphs plus a buffer on each side (WS-21, WS-33).
     * Styles left over from the previous window are cleared.
     * Skipped while the stored matches belong to older
     * text; the rematch scheduled by the edit refreshes them.
     */
    private void refreshHighlights() {
        if (matchesTextVersion != textVersion) {
            return;
        }

        int lastParagraph = codeArea.getParagraphs().size() - 1;
        int[] visible = visibleParagraphRange();
        int firstVisible;
        int lastVisible;
        if (visible == null) {
            // Not laid out yet, or hidden in Folder mode: style the top of
            // the text. The viewport listener corrects it once it is shown.
            firstVisible = 0;
            lastVisible = Math.min(lastParagraph, FALLBACK_VISIBLE_PARAGRAPHS);
        } else {
            firstVisible = visible[0];
            lastVisible = visible[1];
        }

        windowFirstParagraph = Math.max(0, firstVisible - HIGHLIGHT_BUFFER_PARAGRAPHS);
        windowLastParagraph = Math.min(lastParagraph, lastVisible + HIGHLIGHT_BUFFER_PARAGRAPHS);
        int windowStart = codeArea.getAbsolutePosition(windowFirstParagraph, 0);
        int windowEnd = codeArea.getAbsolutePosition(
                windowLastParagraph, codeArea.getParagraph(windowLastParagraph).length());

        HighlightPlanner.Plan plan =
                HighlightPlanner.plan(currentMatches, currentColorOrdinals, selectedMatchIndex, windowStart, windowEnd);

        int length = codeArea.getLength();
        int oldStart = Math.min(styledFrom, length);
        int oldEnd = Math.min(styledTo, length);
        int applyFrom = windowStart;
        int applyTo = windowEnd;
        if (HighlightPlanner.rangesOverlap(oldStart, oldEnd, windowStart, windowEnd)) {
            // One call clears the old window and styles the new one.
            applyFrom = Math.min(windowStart, oldStart);
            applyTo = Math.max(windowEnd, oldEnd);
        } else if (oldEnd > oldStart) {
            // Clear separately, so the lines between the windows are not restyled.
            codeArea.setStyleSpans(oldStart, toStyleSpans(List.of(), oldStart, oldEnd));
        }

        codeArea.setStyleSpans(applyFrom, toStyleSpans(plan.spans(), applyFrom, applyTo));
        emptyMatchOverlay.setPositions(plan.emptyMatchPositions());

        styledFrom = windowStart;
        styledTo = windowEnd;
    }

    /**
     * Convert planned spans into RichTextFX style spans covering
     * [from, to), with no style in the gaps so old highlights clear.
     *
     * @param spans planned spans in text order, all inside [from, to)
     * @param from  first offset to style
     * @param to    offset just past the last one to style
     * @return style spans whose total length is to - from
     */
    private static StyleSpans<Collection<String>> toStyleSpans(List<HighlightPlanner.Span> spans, int from, int to) {
        StyleSpansBuilder<Collection<String>> builder = new StyleSpansBuilder<>();
        int position = from;
        for (HighlightPlanner.Span span : spans) {
            if (span.start() > position) {
                builder.add(Collections.emptyList(), span.start() - position);
            }
            builder.add(Collections.singletonList(span.styleClass()), span.end() - span.start());
            position = span.end();
        }
        // Always add the tail, even when empty: the builder needs at least one span.
        builder.add(Collections.emptyList(), to - position);
        return builder.create();
    }

    /**
     * Called when the visible paragraphs change, from scrolling, resizing,
     * or edits. Queues a highlight refresh only once the viewport nears
     * the edge of the highlighted window, so scrolling within the buffer
     * costs nothing. The refresh runs after the current layout pass,
     * because restyling inside RichTextFX's layout is not safe.
     */
    private void onViewportChanged() {
        if (refreshQueued) {
            return;
        }
        int[] visible = visibleParagraphRange();
        if (visible == null) {
            return;
        }
        int lastParagraph = codeArea.getParagraphs().size() - 1;
        boolean covered = windowFirstParagraph <= Math.max(0, visible[0] - HIGHLIGHT_MARGIN_PARAGRAPHS)
                && windowLastParagraph >= Math.min(lastParagraph, visible[1] + HIGHLIGHT_MARGIN_PARAGRAPHS);
        if (covered) {
            return;
        }
        refreshQueued = true;
        Platform.runLater(() -> {
            refreshQueued = false;
            refreshHighlights();
        });
    }

    /**
     * Find the first and last visible paragraphs, as indexes into all
     * paragraphs. RichTextFX's lastVisibleParToAllParIndex() throws when
     * no paragraphs are visible, which happens briefly mid-scroll while
     * cells are recycled, so the empty case is checked first.
     *
     * @return {first, last}, or null if none are visible right now
     */
    private int[] visibleParagraphRange() {
        if (codeArea.getVisibleParagraphs().isEmpty()) {
            return null;
        }
        int first = codeArea.firstVisibleParToAllParIndex();
        int last = codeArea.lastVisibleParToAllParIndex();
        if (first < 0 || last < 0) {
            return null;
        }
        return new int[] {first, last};
    }

    /**
     * Display the match count summary label.
     *
     * @param count number of matches found
     */
    private void showSummary(long count) {
        summaryLabel.setText(formatSummary(count));
        summaryLabel.setVisible(true);
        summaryLabel.setManaged(true);
    }

    /**
     * Build the summary text for the match count label. Counts above
     * 999 are comma-grouped for readability.
     *
     * @param count total number of matches found
     * @return formatted summary string
     */
    static String formatSummary(long count) {
        if (count == 1) {
            return "1 match";
        }
        return String.format("%,d matches", count);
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
        int saved = settings.getLastFlags();
        for (Map.Entry<ToggleButton, Integer> entry : flagButtons.entrySet()) {
            entry.getKey().setSelected((saved & entry.getValue()) != 0);
        }
    }

    /**
     * Persist the current flag toggle state to settings. A failed write is
     * logged, not thrown: this runs on the FX thread from a toggle, and the
     * toggle itself still applies for the session.
     */
    private void saveFlags() {
        if (settings == null) {
            return;
        }
        try {
            settings.setLastFlags(currentFlagBitmask());
        } catch (UncheckedIOException e) {
            LOG.log(Level.WARNING, "Could not save flags to settings", e);
        }
    }

    /**
     * Sets the text content to match against. Called by the Text mode
     * CodeArea on every edit, or by the folder scanner (W-3) when the
     * shown file changes. Must be called on the FX thread.
     *
     * <p>To change what Text mode shows, replace the CodeArea's text
     * instead (as loadExercise does); its listener calls this. Calling
     * this directly in Text mode would match text the user cannot see.
     *
     * @param text the text content to search
     */
    public void setTextContent(String text) {
        this.textContent = text != null ? text : "";
        textVersion++;
        scheduleMatch();
    }

    @Override
    public boolean hasUnsavedWork() {
        // The Text mode box itself, not textContent, which in Folder mode
        // (W-3) holds the shown file rather than anything the user typed.
        return hasPattern() || codeArea.getLength() > 0;
    }

    @Override
    public boolean hasPattern() {
        String pattern = patternInput.getText();
        return pattern != null && !pattern.isEmpty();
    }

    /**
     * {@inheritDoc}
     *
     * <p>Links the Workspace to the entry, so "Save pattern" offers
     * "Update" and "Save as new" (WS-50). The text and mode are left as
     * they are, so the pattern can be tried on what is already loaded.
     */
    @Override
    public void loadPattern(String name, String pattern, Set<String> flags) {
        linkedPatternName = name;
        patternInput.setText(pattern != null ? pattern : "");
        patternInputWasFocused = false;
        lastCursorPosition = -1;
        applyStringFlags(flags);
    }

    /**
     * {@inheritDoc}
     *
     * <p>The test strings go into the Text mode CodeArea, so they are
     * shown, highlighted, and editable; its listener then rematches. A
     * null list clears the box, since the exercise replaces whatever
     * was there. Confirming the overwrite is the caller's job
     * (TUT-14), using hasUnsavedWork. The load is one edit, so Ctrl+Z
     * in the box brings back the previous text.
     */
    @Override
    public void loadExercise(String pattern, List<String> testStrings) {
        linkedPatternName = null;
        textModeButton.setSelected(true);
        setShown(fileMessage, false);
        patternInput.setText(pattern != null ? pattern : "");
        patternInputWasFocused = false;
        lastCursorPosition = -1;
        codeArea.replaceText(testStrings != null ? String.join("\n", testStrings) : "");
        codeArea.moveTo(0);
        codeArea.showParagraphAtTop(0);
    }

    @Override
    public void insertToken(String token) {
        if (token == null || token.isEmpty()) {
            return;
        }
        int pos = patternInputWasFocused
                ? Math.max(0, Math.min(lastCursorPosition, patternInput.getLength()))
                : patternInput.getLength();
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
