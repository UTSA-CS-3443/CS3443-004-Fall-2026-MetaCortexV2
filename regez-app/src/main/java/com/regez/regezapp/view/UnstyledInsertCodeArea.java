/* *************************************************
 *  Purpose: A CodeArea for Text mode that keeps
 *           inserted text unstyled, so match
 *           highlights never spread into pasted or
 *           dragged text (#91).
 ************************************************* */

package com.regez.regezapp.view;

import java.util.Collection;
import java.util.List;
import javafx.application.Platform;
import javafx.scene.control.IndexRange;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.model.ReadOnlyStyledDocument;
import org.fxmisc.richtext.model.StyledDocument;

/**
 * A CodeArea whose inserted text never carries highlight styles.
 *
 * <p>RichTextFX copies highlights with pasted and dragged text, which
 * would put them outside the styled range the Workspace tracks. It also
 * reports no text change when text is replaced by identical text, so
 * each replace queues a highlight refresh to restore the highlights it
 * removed.
 */
public final class UnstyledInsertCodeArea extends CodeArea {

    /** Changes in a drag-move: one delete plus one insert. */
    private static final int MOVE_CHANGE_COUNT = 2;

    private final Runnable refreshHighlights;

    /**
     * Create the CodeArea.
     *
     * @param refreshHighlights restyles the visible matches; queued after
     *     every replace and does nothing while a rematch is pending
     */
    public UnstyledInsertCodeArea(Runnable refreshHighlights) {
        this.refreshHighlights = refreshHighlights;
    }

    /**
     * Replace a range with the replacement's text, dropping its styles.
     *
     * @param start start of the replaced range
     * @param end end of the replaced range
     * @param replacement the inserted document; only its text is kept
     */
    @Override
    public void replace(
            int start, int end, StyledDocument<Collection<String>, String, Collection<String>> replacement) {
        // Typing, paste, and replaceText pass through here. Undo/redo and drag-moves
        // go through replaceMulti instead, which also inserts unstyled text.
        super.replace(
                start,
                end,
                ReadOnlyStyledDocument.fromString(replacement.getText(), List.of(), List.of(), getSegOps()));
        // Does nothing if the text changed, since a rematch is then pending.
        Platform.runLater(refreshHighlights);
    }

    /**
     * Move the selected text to a new position as one delete plus one
     * plain-text insert, so the moved text loses its highlights.
     *
     * @param position the drop position, measured before the move
     */
    @Override
    public void moveSelectedText(int position) {
        IndexRange selection = getSelection();
        if (selection.getLength() == 0 || (position >= selection.getStart() && position <= selection.getEnd())) {
            super.moveSelectedText(position);
            return;
        }
        String moved = getSelectedText();
        int target = (position > selection.getEnd()) ? position - selection.getLength() : position;
        createMultiChange(MOVE_CHANGE_COUNT)
                .deleteText(selection)
                .insertTextAbsolutely(target, moved)
                .commit();
        selectRange(target, target + moved.length());
    }
}
