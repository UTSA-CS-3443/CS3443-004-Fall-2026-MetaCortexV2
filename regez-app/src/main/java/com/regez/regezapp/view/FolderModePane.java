/* *************************************************
 *  Purpose: The Folder mode controls and tree: the
 *           read-only path field, Browse and Rescan,
 *           scan progress, the folder tree with match
 *           badges and greyed skipped items, and the
 *           footer summary.
 ************************************************* */

package com.regez.regezapp.view;

import com.regez.core.model.scanning.FileContent;
import com.regez.core.model.scanning.FolderMatchResult;
import com.regez.core.model.scanning.FolderTreeBuilder;
import com.regez.core.model.scanning.FolderTreeNode;
import com.regez.core.model.scanning.ScanResult;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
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
 * Left-column content for Folder mode. Sends folder, pattern, and file
 * requests to the scan the Workspace controller supplies, shows the
 * results that scan sends back, and reports file selection and match
 * totals to the Workspace through callbacks, so it knows nothing about
 * the pattern input itself.
 */
public class FolderModePane extends VBox implements FolderScanListener {

    private static final PseudoClass SKIPPED = PseudoClass.getPseudoClass("skipped");
    private static final PseudoClass HAS_MATCHES = PseudoClass.getPseudoClass("has-matches");

    private final FolderScanRequests scan;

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

    private BiConsumer<Path, FileContent> onFileSelected = (path, content) -> {};
    private Consumer<String> onTotalsChanged = totals -> {};
    private Consumer<FolderMatchResult> onMatchesChanged = result -> {};

    private FolderTreeNode rootNode;
    private Path chosenFolder;
    private Path currentFile;
    private boolean showCounts;
    private String patternText = "";

    /**
     * Builds the pane and connects it to its scan.
     *
     * @param connectScan given the listener that receives scan results,
     *     returns the scan this pane sends its requests to. The pane passes
     *     itself, so the scan and the pane can each hold the other.
     * @throws NullPointerException if connectScan is null or returns null
     */
    public FolderModePane(Function<FolderScanListener, FolderScanRequests> connectScan) {
        scan = Objects.requireNonNull(connectScan.apply(this), "connectScan result");

        getStyleClass().add("folder-pane");

        pathField.setEditable(false);
        pathField.setPromptText("No folder chosen");
        pathField.getStyleClass().addAll("folder-path", "mono");
        HBox.setHgrow(pathField, Priority.ALWAYS);

        browseButton.getStyleClass().add("folder-button");
        browseButton.setOnAction(e -> browse());
        rescanButton.getStyleClass().add("folder-button");
        rescanButton.setDisable(true);
        rescanButton.setOnAction(e -> scan.rescan());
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

    /**
     * Sets what runs when a file is shown or the view is cleared.
     *
     * @param handler called with the chosen file and its content, or the
     *     reason it cannot be shown; called with two nulls when a new scan
     *     clears the view
     * @throws NullPointerException if handler is null
     */
    public void setOnFileSelected(BiConsumer<Path, FileContent> handler) {
        this.onFileSelected = Objects.requireNonNull(handler, "handler");
    }

    /**
     * Sets what runs when the match totals change.
     *
     * @param handler called with "12 matches in 3 files", or null when
     *     there is nothing to report
     * @throws NullPointerException if handler is null
     */
    public void setOnTotalsChanged(Consumer<String> handler) {
        this.onTotalsChanged = Objects.requireNonNull(handler, "handler");
    }

    /**
     * Sets what runs when the folder's match result changes.
     *
     * @param handler called with each new match result for the Matches
     *                panel, or null when there are no matches to list (a
     *                new scan began, or the pattern is empty or invalid)
     * @throws NullPointerException if handler is null
     */
    public void setOnMatchesChanged(Consumer<FolderMatchResult> handler) {
        this.onMatchesChanged = Objects.requireNonNull(handler, "handler");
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
        scan.setPattern(patternText, flags);
    }

    /**
     * Asks for a folder, starting in the last one chosen if it still
     * exists, and scans it. Does nothing if the learner cancels.
     */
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
        chosenFolder = chosen.toPath();
        pathField.setText(chosenFolder.toString());
        rescanButton.setDisable(false);
        scan.scan(chosenFolder);
    }

    /**
     * Reads a selected file and passes it to the file-selected callback.
     * Folders are ignored.
     *
     * @param node the selected tree node
     */
    private void loadFile(FolderTreeNode node) {
        if (node.isDirectory()) {
            return;
        }
        Path file = node.getRelativePath();
        currentFile = file;
        scan.readContentAsync(file, content -> {
            // The read can finish after the user picked another file or a new scan began.
            if (file.equals(currentFile)) {
                onFileSelected.accept(file, content);
            }
        });
    }

    /**
     * Clears the tree, footer, warnings, totals, matches, and file view
     * from the last scan, and shows indeterminate progress.
     *
     * @param folder the folder being scanned
     */
    @Override
    public void onScanStarted(Path folder) {
        rootNode = null;
        currentFile = null;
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

    /**
     * Shows how many files have been read.
     *
     * @param filesRead files read so far
     */
    @Override
    public void onScanProgress(int filesRead) {
        showProgress("Reading folder… " + filesRead + " files", ProgressBar.INDETERMINATE_PROGRESS);
    }

    /**
     * Builds the tree, named after the folder, and shows the scan summary
     * and, if the file cap was hit, the cap warning.
     *
     * @param folder the folder that was scanned
     * @param result every file and folder found
     */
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

    /** Clears an earlier failure and shows that matching has started. */
    @Override
    public void onMatchStarted() {
        setFailure(null);
        showProgress("Scanning…", ProgressBar.INDETERMINATE_PROGRESS);
    }

    /**
     * Shows how many files have been matched.
     *
     * @param processed files matched so far
     * @param total files to match
     */
    @Override
    public void onMatchProgress(int processed, int total) {
        showProgress("Scanning " + processed + " of " + total + " files", total == 0 ? 0 : (double) processed / total);
    }

    /**
     * Shows the match counts on the tree and reports the totals and
     * matches, or clears them for an empty pattern. After a new scan,
     * also opens the first file with a match.
     *
     * @param result the matches in each file
     */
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
        } else {
            FolderTreeBuilder.clearCounts(rootNode);
            onTotalsChanged.accept(null);
            onMatchesChanged.accept(null);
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

    /**
     * Shows the failure and clears the last pattern's results.
     *
     * @param message what went wrong; safe to show
     */
    @Override
    public void onFailure(String message) {
        hideProgress();
        setFailure(message);
        // Drop the previous pattern's totals, match rows, and tree counts so
        // none of them stay shown or clickable after a failed match.
        onTotalsChanged.accept(null);
        onMatchesChanged.accept(null);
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

    /**
     * Finds a file's item in the tree, depth first.
     *
     * @param from the item to search from, or null
     * @param target path of the file relative to the chosen folder
     * @return the file's item, or null if it is not under from
     */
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

    /**
     * Builds tree items for a node and everything under it.
     *
     * @param node the node
     * @return the node's item, with its children's items added
     */
    private static TreeItem<FolderTreeNode> toItem(FolderTreeNode node) {
        TreeItem<FolderTreeNode> item = new TreeItem<>(node);
        for (FolderTreeNode child : node.getChildren()) {
            item.getChildren().add(toItem(child));
        }
        return item;
    }

    /**
     * Shows the progress row.
     *
     * @param text what is happening
     * @param progress from 0 to 1, or INDETERMINATE_PROGRESS
     */
    private void showProgress(String text, double progress) {
        progressLabel.setText(text);
        progressBar.setProgress(progress);
        progressBox.setManaged(true);
        progressBox.setVisible(true);
    }

    /** Hides the progress row and frees its space. */
    private void hideProgress() {
        progressBox.setManaged(false);
        progressBox.setVisible(false);
    }

    /**
     * Shows or hides the file cap warning.
     *
     * @param text the warning, or null to hide it
     */
    private void setCapWarning(String text) {
        capWarning.setText(text == null ? "" : text);
        capWarning.setManaged(text != null);
        capWarning.setVisible(text != null);
    }

    /**
     * Shows or hides the failure message.
     *
     * @param text the message, or null to hide it
     */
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

        /** Lays out the name, a spacer, and the badge. */
        NodeCell() {
            HBox.setHgrow(spacer, Priority.ALWAYS);
            name.getStyleClass().add("folder-node-name");
            badge.getStyleClass().add("match-badge");
        }

        /**
         * Shows a node, or clears the cell when it holds none. The badge
         * shows only while counts are shown and never on a skipped item.
         *
         * @param node the node, or null
         * @param empty true if the cell holds no node
         */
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
