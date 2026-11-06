/* *************************************************
 *  Purpose: Read-only view of one scanned file for
 *           Folder mode: a header with the path
 *           relative to the chosen folder, and the
 *           file's contents below it.
 ************************************************* */

package com.regez.regezapp.workspace.folder;

import java.nio.file.Path;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Center-column file viewer. Shows a placeholder message until a file is
 * selected, and a message instead of text for files that were skipped or
 * could not be read.
 */
public class FileViewPane extends VBox {

    private static final String EMPTY_MESSAGE = "Select a file to view it";

    private final Label header = new Label();
    private final TextArea body = new TextArea();
    private final Label message = new Label(EMPTY_MESSAGE);

    public FileViewPane() {
        getStyleClass().add("file-view");

        header.getStyleClass().addAll("file-view-header", "mono");
        header.setMaxWidth(Double.MAX_VALUE);

        body.setEditable(false);
        body.getStyleClass().addAll("file-view-body", "mono");

        message.getStyleClass().add("screen-note");

        StackPane stack = new StackPane(body, message);
        VBox.setVgrow(stack, Priority.ALWAYS);
        getChildren().addAll(header, stack);
        clear();
    }

    /**
     * Show a file.
     *
     * @param relativePath path relative to the chosen folder (header text)
     * @param content      the file's text, or the reason it cannot be shown
     * @throws IllegalArgumentException if either argument is null
     */
    public void show(Path relativePath, FolderScanCoordinator.FileContent content) {
        if (relativePath == null || content == null) {
            throw new IllegalArgumentException("Path and content must not be null");
        }
        header.setText(relativePath.toString());
        if (content.text() != null) {
            body.setText(content.text());
            body.positionCaret(0);
            showBody(true);
        } else {
            message.setText(content.error());
            showBody(false);
        }
    }

    /** Return to the empty state. */
    public void clear() {
        header.setText("");
        body.clear();
        message.setText(EMPTY_MESSAGE);
        showBody(false);
    }

    private void showBody(boolean showText) {
        body.setVisible(showText);
        message.setVisible(!showText);
    }
}
