/* *************************************************
 *  Purpose: The Folder mode controls and tree: the
 *           read-only path field, Browse and Rescan,
 *           scan progress, the folder tree with match
 *           badges and greyed skipped items, and the
 *           footer summary. Requests every match in
 *           the file being viewed, for its highlights.
 ************************************************* */

package com.regez.regezapp.workspace.folder;

import com.regez.core.io.FileReader;
import com.regez.core.matching.MatchPositions;
import com.regez.core.matching.MatchService;
import com.regez.core.scanning.FolderMatchResult;
import com.regez.core.scanning.FolderScanner;
import com.regez.core.scanning.ScanResult;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;

/**
 * Left-column content for Folder mode. Owns a FolderScanCoordinator and
 * reports file selection and match totals to the Workspace through
 * callbacks, so it knows nothing about the pattern input itself.
 */
public class FolderModePane extends VBox implements FolderScanCoordinator.Listener {

    private static final PseudoClass SKIPPED = PseudoClass.getPseudoClass("skipped");
    private static final PseudoClass HAS_MATCHES = PseudoClass.getPseudoClass("has-matches");

    private final FolderScanCoordinator coordinator;

    private final TextField pathField = new TextField();
    private final Button browseButton = new Button("Browse");
    private final Button rescanButton = new Button("Rescan");
    private final ProgressBar progressBar = new ProgressBar();
    private final Label progressLabel = new Label();
    private final HBox progressBox = new HBox(8, progressBar, progressLabel);
    private final TreeView<FolderTreeNode> tree = new TreeView<>();
    private final Label capWarning = new Label();
    private final Label failure = new Label();
    private final Label footer = new Label();

    private BiConsumer<Path, FolderScanCoordinator.FileContent> onFileSelected = (path, content) -> {};
    private Consumer<String> onTotalsChanged = totals -> {};
    private Consumer<FolderMatchResult> onMatchesChanged = result -> {};
    private Consumer<MatchPositions> onFileMatchesChanged = matches -> {};
    private Runnable onFileHighlightsStale = () -> {};

    private FolderTreeNode rootNode;
    private Path chosenFolder;
    private Path currentFile;

    /** Text of currentFile as read, or null if it is loading or cannot be shown. */
    private String currentText;

    private boolean showCounts;
    private String patternText = "";

    public FolderModePane() {
        this(new FileReader());
    }

    private FolderModePane(FileReader fileReader) {
        this(fileReader, new FolderScanner(fileReader, new MatchService()));
    }

    /**
     * Create the pane around a given scanner, so tests can control when a
     * folder match finishes.
     *
     * @param fileReader reads files whose content was not cached
     * @param scanner    scans and matches the chosen folder
     */
    FolderModePane(FileReader fileReader, FolderScanner scanner) {
        coordinator = new FolderScanCoordinator(scanner, fileReader, Platform::runLater, this);

        getStyleClass().add("folder-pane");

        pathField.setEditable(false);
        pathField.setPromptText("No folder chosen");
        pathField.getStyleClass().addAll("folder-path", "mono");
        HBox.setHgrow(pathField, Priority.ALWAYS);

        browseButton.getStyleClass().add("folder-button");
        browseButton.setOnAction(e -> browse());
        rescanButton.getStyleClass().add("folder-button");
        rescanButton.setDisable(true);
        rescanButton.setOnAction(e -> coordinator.rescan());
        HBox buttons = new HBox(8, browseButton, rescanButton);

        progressBar.setMaxWidth(80);
        progressLabel.getStyleClass().add("screen-note");
        progressBox.setManaged(false);
        progressBox.setVisible(false);

        tree.setShowRoot(true);
        tree.setCellFactory(view -> new NodeCell());
        tree.getStyleClass().add("folder-tree");
        tree.getSelectionModel().selectedItemProperty().addListener((obs, old, item) -> {
            if (item != null) {
                loadFile(item.getValue());
            }
        });
        VBox.setVgrow(tree, Priority.ALWAYS);

        capWarning.setWrapText(true);
        capWarning.getStyleClass().add("folder-cap-warning");
        capWarning.setManaged(false);
        capWarning.setVisible(false);

        failure.setWrapText(true);
        failure.getStyleClass().add("folder-cap-warning");
        setFailure(null);

        footer.setWrapText(true);
        footer.getStyleClass().add("folder-footer");

        getChildren().addAll(pathField, buttons, progressBox, tree, capWarning, failure, footer);
    }

    /** @param handler called with the chosen file and its content, or the reason it cannot be shown */
    public void setOnFileSelected(BiConsumer<Path, FolderScanCoordinator.FileContent> handler) {
        this.onFileSelected = Objects.requireNonNull(handler, "handler");
    }

    /** @param handler called with "12 matches in 3 files", or null when there is nothing to report */
    public void setOnTotalsChanged(Consumer<String> handler) {
        this.onTotalsChanged = Objects.requireNonNull(handler, "handler");
    }

    /**
     * @param handler called with each new match result for the Matches
     *                panel, or null when there are no matches to list (a
     *                new scan began, or the pattern is empty or invalid)
     */
    public void setOnMatchesChanged(Consumer<FolderMatchResult> handler) {
        this.onMatchesChanged = Objects.requireNonNull(handler, "handler");
    }

    /**
     * Set the receiver of the viewed file's matches, for its highlights.
     *
     * @param handler called with every match in the file last passed to
     *                the file-selected callback, in its text as read; empty
     *                when the pattern is empty or invalid or the match
     *                failed. Called again after each folder match finishes
     *                or fails; not called for a file that could not be read.
     */
    public void setOnFileMatchesChanged(Consumer<MatchPositions> handler) {
        this.onFileMatchesChanged = Objects.requireNonNull(handler, "handler");
    }

    /**
     * Set the receiver of the notice that the viewed file's highlights are
     * out of date.
     *
     * @param handler called when a folder match starts, such as after a
     *                pattern or flag change; every highlight in the viewed
     *                file belongs to the previous match, and new ones arrive
     *                through the file-matches callback once it finishes
     */
    public void setOnFileHighlightsStale(Runnable handler) {
        this.onFileHighlightsStale = Objects.requireNonNull(handler, "handler");
    }

    /**
     * Rerun the match stage for a new pattern or flags. Does no regex
     * work itself, so it is safe to call on the FX thread. Callers pass
     * an empty pattern when the pattern is invalid: the Workspace checks
     * it through MatchService on its background executor and shows the
     * error itself, so the tree just shows no counts.
     *
     * @param regex the pattern text, already checked by the caller; null
     *              is treated as empty
     * @param flags Pattern flag bitmask
     */
    public void setPattern(String regex, int flags) {
        patternText = regex == null ? "" : regex;
        coordinator.setPattern(patternText, flags);
    }

    private void browse() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Choose a folder to search");
        if (chosenFolder != null && Files.isDirectory(chosenFolder)) {
            chooser.setInitialDirectory(chosenFolder.toFile());
        }
        File chosen = chooser.showDialog(getScene().getWindow());
        if (chosen == null) {
            return;
        }
        scan(chosen.toPath());
    }

    /**
     * Show a folder as the chosen one and scan it.
     *
     * @param folder the folder to search
     */
    void scan(Path folder) {
        chosenFolder = folder;
        pathField.setText(folder.toString());
        rescanButton.setDisable(false);
        coordinator.scan(folder);
    }

    private void loadFile(FolderTreeNode node) {
        if (node.isDirectory()) {
            return;
        }
        Path file = node.getRelativePath();
        currentFile = file;
        currentText = null;
        coordinator.cancelFileMatch();
        coordinator.readContentAsync(file, content -> {
            // The read can finish after the user picked another file or a new scan began.
            if (file.equals(currentFile)) {
                onFileSelected.accept(file, content);
                currentText = content.text();
                matchCurrentFile();
            }
        });
    }

    /**
     * Find every match in the viewed file with the current pattern and
     * report them, so its highlights cover matches past the 10,000 the
     * folder match stores (WS-21). Does nothing if no file text is shown.
     */
    private void matchCurrentFile() {
        if (currentText == null) {
            return;
        }
        Path file = currentFile;
        coordinator.matchFileAsync(currentText, matches -> {
            if (file.equals(currentFile)) {
                onFileMatchesChanged.accept(matches);
            }
        });
    }

    @Override
    public void onScanStarted(Path folder) {
        rootNode = null;
        currentFile = null;
        currentText = null;
        showCounts = false;
        tree.setRoot(null);
        footer.setText("");
        setCapWarning(null);
        setFailure(null);
        onTotalsChanged.accept(null);
        onMatchesChanged.accept(null);
        onFileSelected.accept(null, null);
        showProgress("Reading folder…", ProgressBar.INDETERMINATE_PROGRESS);
    }

    @Override
    public void onScanProgress(int filesRead) {
        showProgress("Reading folder… " + filesRead + " files", ProgressBar.INDETERMINATE_PROGRESS);
    }

    @Override
    public void onScanFinished(Path folder, ScanResult result) {
        Path fileName = folder.getFileName();
        String rootName = fileName == null ? folder.toString() : fileName.toString();
        rootNode = FolderTreeBuilder.build(rootName, result.getEntries());
        TreeItem<FolderTreeNode> rootItem = toItem(rootNode);
        rootItem.setExpanded(true);
        tree.setRoot(rootItem);
        footer.setText(ScanSummaryFormatter.format(rootNode));
        setCapWarning(result.isFileCapReached() ? ScanSummaryFormatter.capWarning(result.getFilesScanned()) : null);
    }

    @Override
    public void onMatchStarted() {
        setFailure(null);
        onFileHighlightsStale.run();
        showProgress("Scanning…", ProgressBar.INDETERMINATE_PROGRESS);
    }

    @Override
    public void onMatchProgress(int processed, int total) {
        showProgress("Scanning " + processed + " of " + total + " files", total == 0 ? 0 : (double) processed / total);
    }

    @Override
    public void onMatchFinished(FolderMatchResult result) {
        hideProgress();
        if (rootNode == null) {
            return;
        }
        showCounts = !patternText.isEmpty();
        if (showCounts) {
            FolderTreeBuilder.applyCounts(rootNode, result);
            onTotalsChanged.accept(
                    ScanSummaryFormatter.matchTotals(result.getTotalMatches(), result.getFilesMatched()));
            onMatchesChanged.accept(result);
            matchCurrentFile();
        } else {
            FolderTreeBuilder.clearCounts(rootNode);
            onTotalsChanged.accept(null);
            onMatchesChanged.accept(null);
            onFileMatchesChanged.accept(MatchPositions.empty());
        }
        tree.refresh();

        // A new scan clears currentFile, so this covers "first match after a scan"
        // even when the pattern is typed later; once a file is selected, pattern
        // changes leave it alone.
        if (currentFile == null) {
            Path first = FolderTreeBuilder.firstMatchingFile(rootNode);
            if (first != null) {
                selectFile(first);
            }
        }
    }

    @Override
    public void onFailure(String message) {
        hideProgress();
        setFailure(message);
        // Drop the previous pattern's totals, match rows, and tree counts so
        // none of them stay shown or clickable after a failed match.
        onTotalsChanged.accept(null);
        onMatchesChanged.accept(null);
        onFileMatchesChanged.accept(MatchPositions.empty());
        showCounts = false;
        if (rootNode != null) {
            FolderTreeBuilder.clearCounts(rootNode);
            tree.refresh();
        }
    }

    /**
     * Select a file in the tree, expanding its folders, and show it
     * through the file-selected callback. If the file is already
     * selected, the selection does not change, so no callback follows.
     *
     * @param relativePath path of the file relative to the chosen folder
     * @return true if the file is in the tree
     */
    public boolean selectFile(Path relativePath) {
        TreeItem<FolderTreeNode> item = find(tree.getRoot(), relativePath);
        if (item == null) {
            return false;
        }
        for (TreeItem<FolderTreeNode> parent = item.getParent(); parent != null; parent = parent.getParent()) {
            parent.setExpanded(true);
        }
        tree.getSelectionModel().select(item);
        tree.scrollTo(tree.getRow(item));
        return true;
    }

    private static TreeItem<FolderTreeNode> find(TreeItem<FolderTreeNode> from, Path target) {
        if (from == null) {
            return null;
        }
        if (from.getValue().getRelativePath().equals(target) && !from.getValue().isDirectory()) {
            return from;
        }
        for (TreeItem<FolderTreeNode> child : from.getChildren()) {
            TreeItem<FolderTreeNode> found = find(child, target);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static TreeItem<FolderTreeNode> toItem(FolderTreeNode node) {
        TreeItem<FolderTreeNode> item = new TreeItem<>(node);
        for (FolderTreeNode child : node.getChildren()) {
            item.getChildren().add(toItem(child));
        }
        return item;
    }

    private void showProgress(String text, double progress) {
        progressLabel.setText(text);
        progressBar.setProgress(progress);
        progressBox.setManaged(true);
        progressBox.setVisible(true);
    }

    private void hideProgress() {
        progressBox.setManaged(false);
        progressBox.setVisible(false);
    }

    private void setCapWarning(String text) {
        capWarning.setText(text == null ? "" : text);
        capWarning.setManaged(text != null);
        capWarning.setVisible(text != null);
    }

    private void setFailure(String text) {
        failure.setText(text == null ? "" : text);
        failure.setManaged(text != null);
        failure.setVisible(text != null);
    }

    /** One row: name on the left, match badge on the right, greyed with a hover reason if skipped. */
    private final class NodeCell extends TreeCell<FolderTreeNode> {

        private final Label name = new Label();
        private final Label badge = new Label();
        private final Region spacer = new Region();
        private final HBox row = new HBox(6, name, spacer, badge);
        private final Tooltip reason = new Tooltip();

        NodeCell() {
            HBox.setHgrow(spacer, Priority.ALWAYS);
            name.getStyleClass().add("folder-node-name");
            badge.getStyleClass().add("match-badge");
        }

        @Override
        protected void updateItem(FolderTreeNode node, boolean empty) {
            super.updateItem(node, empty);
            if (empty || node == null) {
                setGraphic(null);
                setTooltip(null);
                pseudoClassStateChanged(SKIPPED, false);
                return;
            }
            boolean skipped = node.isSkipped();
            name.setText(node.getName());
            pseudoClassStateChanged(SKIPPED, skipped);
            if (skipped) {
                reason.setText("Skipped: " + node.getSkipReason().getDisplayText());
                setTooltip(reason);
            } else {
                setTooltip(null);
            }

            boolean badgeVisible = showCounts && !skipped;
            badge.setVisible(badgeVisible);
            badge.setManaged(badgeVisible);
            badge.setText(Long.toString(node.getMatchCount()));
            badge.pseudoClassStateChanged(HAS_MATCHES, node.getMatchCount() > 0);
            setGraphic(row);
        }
    }
}
