/* *************************************************
 *  Purpose: Read-only view of one scanned file for
 *           Folder mode: a header with the path
 *           relative to the chosen folder, and the
 *           file's contents with line numbers below
 *           it. Can reveal one match, for the
 *           Matches panel.
 ************************************************* */

package com.regez.regezapp.view;

import com.regez.regezapp.controller.FolderScanCoordinator;
import com.regez.regezapp.controller.ViewOffsetMap;
import java.nio.file.Path;
import java.util.Collections;
import javafx.scene.control.Label;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.fxmisc.flowless.VirtualizedScrollPane;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.LineNumberFactory;
import org.fxmisc.richtext.model.TwoDimensional.Bias;
import org.fxmisc.richtext.util.UndoUtils;

/**
 * Center-column file viewer. Shows a placeholder message until a file is
 * selected, and a message instead of text for files that were skipped or
 * could not be read. The text is a read-only RichTextFX CodeArea (WS-23)
 * with line numbers (WS-20), styled like the Text mode view, so a match
 * can be scrolled to and marked.
 */
public class FileViewPane extends VBox {

    private static final String EMPTY_MESSAGE = "Select a file to view it";

    /** Style class of a revealed match; the same one Text mode uses for its selected match. */
    private static final String REVEALED_STYLE = "match-selected";

    private final Label header = new Label();
    private final CodeArea body = new CodeArea();
    private final VirtualizedScrollPane<CodeArea> bodyScroll = new VirtualizedScrollPane<>(body);
    private final Label message = new Label(EMPTY_MESSAGE);

    /** Range [revealedFrom, revealedTo) carrying the reveal style; empty when nothing is revealed. */
    private int revealedFrom;

    private int revealedTo;

    /** Converts offsets in the shown file's text to the view, which turns each \r\n into one \n. */
    private ViewOffsetMap offsets = ViewOffsetMap.none();

    public FileViewPane() {
        getStyleClass().add("file-view");

        header.getStyleClass().addAll("file-view-header", "mono");
        header.setMaxWidth(Double.MAX_VALUE);

        body.setEditable(false);
        // Read-only, so there is nothing to undo; also stops each shown
        // file from piling up in an undo history.
        body.setUndoManager(UndoUtils.noOpUndoManager());
        body.setParagraphGraphicFactory(LineNumberFactory.get(body));
        bodyScroll.getStyleClass().add("content-area");

        message.getStyleClass().add("screen-note");

        StackPane stack = new StackPane(bodyScroll, message);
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
            setBodyText(content.text());
            offsets = ViewOffsetMap.of(content.text());
            showBody(true);
        } else {
            setBodyText("");
            offsets = ViewOffsetMap.none();
            message.setText(content.error());
            showBody(false);
        }
    }

    /** Return to the empty state. */
    public void clear() {
        header.setText("");
        setBodyText("");
        offsets = ViewOffsetMap.none();
        message.setText(EMPTY_MESSAGE);
        showBody(false);
    }

    /**
     * Mark one match and scroll it to the middle of the view unless it is
     * already visible (WS-31). Offsets are clamped to the shown text, in
     * case the file changed on disk after the scan. Only one match is
     * marked at a time; revealing another clears the previous mark.
     *
     * @param start start offset of the match (inclusive) in the file's
     *              text as read, the text the match ran on; converted
     *              here because the view stores each \r\n as one \n
     * @param end   end offset of the match (exclusive), likewise; equal to
     *              start for a zero-length match, which only moves the
     *              caret there
     */
    public void reveal(int start, int end) {
        int length = body.getLength();
        int from = Math.max(0, Math.min(offsets.toView(Math.max(0, start)), length));
        int to = Math.max(from, Math.min(offsets.toView(Math.max(0, end)), length));

        clearReveal();
        if (to > from) {
            body.setStyle(from, to, Collections.singletonList(REVEALED_STYLE));
            revealedFrom = from;
            revealedTo = to;
        }
        body.moveTo(from);

        int paragraph = body.offsetToPosition(from, Bias.Forward).getMajor();
        if (!isParagraphVisible(paragraph)) {
            body.showParagraphAtCenter(paragraph);
        }
    }

    /**
     * Replace the shown text and scroll to the top. Replacing the text
     * also drops any reveal style.
     *
     * @param text the new text
     */
    private void setBodyText(String text) {
        revealedFrom = 0;
        revealedTo = 0;
        body.replaceText(text);
        body.moveTo(0);
        body.showParagraphAtTop(0);
    }

    /**
     * Remove the mark from the last revealed match, for when the matches
     * it came from are replaced. The view does not scroll.
     */
    public void clearReveal() {
        int to = Math.min(revealedTo, body.getLength());
        if (revealedFrom < to) {
            body.setStyle(revealedFrom, to, Collections.emptyList());
        }
        revealedFrom = 0;
        revealedTo = 0;
    }

    /**
     * Whether a paragraph is on screen. RichTextFX throws from
     * lastVisibleParToAllParIndex() when nothing is visible (not laid out
     * yet, or mid-scroll), so that case counts as not visible.
     *
     * @param paragraph index of the paragraph
     * @return true if it is visible now
     */
    private boolean isParagraphVisible(int paragraph) {
        if (body.getVisibleParagraphs().isEmpty()) {
            return false;
        }
        int first = body.firstVisibleParToAllParIndex();
        int last = body.lastVisibleParToAllParIndex();
        return first >= 0 && paragraph >= first && paragraph <= last;
    }

    private void showBody(boolean showText) {
        bodyScroll.setVisible(showText);
        message.setVisible(!showText);
    }
}
