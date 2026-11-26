/* *************************************************
 *  Purpose: Read-only view of one scanned file for
 *           Folder mode: a header with the path
 *           relative to the chosen folder, and the
 *           file's contents with line numbers below
 *           it. Highlights every match in the
 *           file and can reveal one, for the Matches
 *           panel.
 ************************************************* */

package com.regez.regezapp.workspace.folder;

import com.regez.core.matching.MatchPositions;
import com.regez.regezapp.workspace.EmptyMatchOverlay;
import com.regez.regezapp.workspace.HighlightPlanner;
import com.regez.regezapp.workspace.MatchHighlighter;
import java.nio.file.Path;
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
 * with line numbers (WS-20), highlighted the same way as the Text mode
 * view (WS-21), so a match can be scrolled to and marked.
 */
public class FileViewPane extends VBox {

    private static final String EMPTY_MESSAGE = "Select a file to view it";

    /** Marks a revealed range as empty. */
    private static final int NONE = -1;

    private final Label header = new Label();
    private final CodeArea body = new CodeArea();
    private final VirtualizedScrollPane<CodeArea> bodyScroll = new VirtualizedScrollPane<>(body);
    private final Label message = new Label(EMPTY_MESSAGE);
    private final EmptyMatchOverlay emptyMatchOverlay = new EmptyMatchOverlay(body);

    /** The view is read-only, so its matches always fit its text. */
    private final MatchHighlighter highlighter = new MatchHighlighter(body, emptyMatchOverlay, () -> true);

    /**
     * The last revealed match, in the file's text as read, so it can be
     * selected once the file's matches arrive; NONE when nothing is
     * revealed.
     */
    private int revealedStart = NONE;

    private int revealedEnd = NONE;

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

        StackPane stack = new StackPane(bodyScroll, emptyMatchOverlay, message);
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
     * Highlight every match in the shown file (WS-21). Only the lines on
     * and near the screen are styled (WS-33). A revealed match among them
     * gets the selected highlight.
     *
     * @param matches every match in the shown file, in Matcher.find()
     *                order and in the file's text as read; empty to clear
     * @throws IllegalArgumentException if matches is null
     */
    public void setMatches(MatchPositions matches) {
        if (matches == null) {
            throw new IllegalArgumentException("Matches must not be null");
        }
        highlighter.setMatches(matches, offsets, HighlightPlanner.indexOf(matches, revealedStart, revealedEnd));
    }

    /**
     * Give one match the selected highlight and scroll it to the middle
     * of the view unless it is already visible (WS-31). Offsets are
     * clamped to the shown text, in case the file changed on disk after
     * the scan. Only one match is selected at a time; revealing another
     * returns the previous one to its normal highlight. If the file's
     * matches have not arrived yet, the match is selected when they do.
     *
     * @param start start offset of the match (inclusive) in the file's
     *              text as read, the text the match ran on; converted
     *              here because the view stores each \r\n as one \n
     * @param end   end offset of the match (exclusive), likewise; equal to
     *              start for a zero-length match
     */
    public void reveal(int start, int end) {
        revealedStart = start;
        revealedEnd = end;
        highlighter.setSelectedIndex(HighlightPlanner.indexOf(highlighter.getMatches(), start, end));

        int from = Math.max(0, Math.min(offsets.toView(Math.max(0, start)), body.getLength()));
        body.moveTo(from);
        int paragraph = body.offsetToPosition(from, Bias.Forward).getMajor();
        int[] visible = highlighter.visibleParagraphRange();
        if (visible == null || paragraph < visible[0] || paragraph > visible[1]) {
            body.showParagraphAtCenter(paragraph);
        }
    }

    /**
     * Replace the shown text and scroll to the top. The old file's
     * matches and reveal are dropped first, so they never land on the
     * new text.
     *
     * @param text the new text
     */
    private void setBodyText(String text) {
        revealedStart = NONE;
        revealedEnd = NONE;
        highlighter.clear();
        body.replaceText(text);
        body.moveTo(0);
        body.showParagraphAtTop(0);
    }

    /**
     * Return the last revealed match to its normal highlight, for when
     * the matches it came from are replaced. The view does not scroll.
     */
    public void clearReveal() {
        revealedStart = NONE;
        revealedEnd = NONE;
        highlighter.setSelectedIndex(-1);
    }

    private void showBody(boolean showText) {
        bodyScroll.setVisible(showText);
        emptyMatchOverlay.setVisible(showText);
        message.setVisible(!showText);
    }
}
