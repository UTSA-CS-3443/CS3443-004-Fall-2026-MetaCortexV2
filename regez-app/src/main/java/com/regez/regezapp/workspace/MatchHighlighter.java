/* *************************************************
 *  Purpose: Draws match highlights in a CodeArea,
 *           styling only the visible lines plus a
 *           buffer (WS-21, WS-33). Shared by the Text
 *           mode content view and the Folder mode file
 *           view so both highlight the same way.
 ************************************************* */

package com.regez.regezapp.workspace;

import com.regez.core.matching.MatchPositions;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.model.StyleSpans;
import org.fxmisc.richtext.model.StyleSpansBuilder;

/**
 * Keeps a CodeArea's match highlights and zero-length markers in step
 * with a set of match positions, the selected match, and the viewport.
 * Only the visible paragraphs plus a buffer are styled; scrolling near
 * the edge of that window restyles it. FX thread only.
 */
public final class MatchHighlighter {

    /** Paragraphs styled above and below the visible ones (WS-33). */
    private static final int BUFFER_PARAGRAPHS = 50;

    /**
     * How close the viewport may get to the edge of the highlighted
     * window before it is restyled. Smaller than the buffer, so a
     * refresh happens before unstyled lines scroll into view.
     */
    private static final int MARGIN_PARAGRAPHS = 10;

    /** Paragraphs treated as visible before the view is laid out. */
    private static final int FALLBACK_VISIBLE_PARAGRAPHS = 60;

    private final CodeArea area;
    private final EmptyMatchOverlay overlay;
    private final BooleanSupplier isMatchesCurrent;

    private MatchPositions matches = MatchPositions.empty();

    /** HighlightPlanner.colorOrdinals(matches); replaced with matches. */
    private int[] colorOrdinals = new int[0];

    private OffsetMapping mapping = OffsetMapping.IDENTITY;

    /** Index into matches of the selected match, or -1 for none. */
    private int selectedIndex = -1;

    /** Character range [styledFrom, styledTo) that may carry highlight styles. */
    private int styledFrom;

    private int styledTo;

    /** Paragraph range the current highlights cover, including the buffer. */
    private int windowFirstParagraph = -1;

    private int windowLastParagraph = -1;

    /** True while a viewport-driven refresh is waiting to run. */
    private boolean refreshQueued;

    /**
     * Create a highlighter and start following the area's edits and
     * viewport.
     *
     * @param area             the view to style
     * @param overlay          draws zero-length match markers over area (WS-16)
     * @param isMatchesCurrent false while the stored matches belong to
     *                         older text, which skips every refresh until
     *                         new matches arrive
     * @throws IllegalArgumentException if any argument is null
     */
    public MatchHighlighter(CodeArea area, EmptyMatchOverlay overlay, BooleanSupplier isMatchesCurrent) {
        if (area == null || overlay == null || isMatchesCurrent == null) {
            throw new IllegalArgumentException("Arguments must not be null");
        }
        this.area = area;
        this.overlay = overlay;
        this.isMatchesCurrent = isMatchesCurrent;
        area.plainTextChanges().subscribe(change -> {
            // Edits move existing highlights, and inserted text is never
            // highlighted, so the styled range moves with the edit.
            HighlightPlanner.Range styled = HighlightPlanner.rangeAfterEdit(
                    new HighlightPlanner.Range(styledFrom, styledTo),
                    change.getPosition(),
                    change.getRemovalEnd(),
                    change.getNetLength());
            styledFrom = styled.start();
            styledTo = styled.end();
        });
        area.getVisibleParagraphs().addListener((InvalidationListener) obs -> onViewportChanged());
    }

    /**
     * Replace the matches and restyle (skipped while the matches are not
     * current).
     *
     * @param newMatches    every match position in Matcher.find() order,
     *                      in the source text's offsets
     * @param newMapping    converts between source offsets and the area's offsets
     * @param newSelected   index into newMatches of the selected match, or -1
     * @throws IllegalArgumentException if newMatches or newMapping is null,
     *         or newSelected is out of range
     */
    public void setMatches(MatchPositions newMatches, OffsetMapping newMapping, int newSelected) {
        if (newMatches == null || newMapping == null) {
            throw new IllegalArgumentException("Matches and mapping must not be null");
        }
        checkIndex(newMatches, newSelected);
        matches = newMatches;
        colorOrdinals = HighlightPlanner.colorOrdinals(newMatches);
        mapping = newMapping;
        selectedIndex = newSelected;
        refresh();
    }

    /** Drop every match and clear the highlights. */
    public void clear() {
        setMatches(MatchPositions.empty(), OffsetMapping.IDENTITY, -1);
    }

    /**
     * Get the stored matches.
     *
     * @return every stored match position, in source offsets
     */
    public MatchPositions getMatches() {
        return matches;
    }

    /**
     * Get the selected match.
     *
     * @return the selected match's index, or -1 for none
     */
    public int getSelectedIndex() {
        return selectedIndex;
    }

    /**
     * Change the selected match and restyle if it actually changed, so
     * caret moves inside one match cost nothing.
     *
     * @param index index into the matches, or -1 for none
     * @return true if the selection changed
     * @throws IllegalArgumentException if index is out of range
     */
    public boolean setSelectedIndex(int index) {
        checkIndex(matches, index);
        if (index == selectedIndex) {
            return false;
        }
        selectedIndex = index;
        refresh();
        return true;
    }

    /**
     * Restyle the view so the highlight window covers the visible
     * paragraphs plus a buffer on each side (WS-21, WS-33). Styles left
     * over from the previous window are cleared. Skipped while the stored
     * matches belong to older text.
     */
    public void refresh() {
        if (!isMatchesCurrent.getAsBoolean()) {
            return;
        }
        int lastParagraph = area.getParagraphs().size() - 1;
        int[] visible = visibleParagraphRange();
        // Without a layout (hidden, or not shown yet) the top of the text is
        // styled; the viewport listener corrects it once the view is shown.
        int firstVisible = 0;
        int lastVisible = Math.min(lastParagraph, FALLBACK_VISIBLE_PARAGRAPHS);
        if (visible != null) {
            firstVisible = visible[0];
            lastVisible = visible[1];
        }
        windowFirstParagraph = Math.max(0, firstVisible - BUFFER_PARAGRAPHS);
        windowLastParagraph = Math.min(lastParagraph, lastVisible + BUFFER_PARAGRAPHS);
        int windowStart = area.getAbsolutePosition(windowFirstParagraph, 0);
        int windowEnd = area.getAbsolutePosition(
                windowLastParagraph, area.getParagraph(windowLastParagraph).length());

        HighlightPlanner.Plan plan =
                HighlightPlanner.plan(matches, colorOrdinals, selectedIndex, windowStart, windowEnd, mapping);
        applyPlan(plan, windowStart, windowEnd);
        overlay.setPositions(plan.emptyMatchPositions());
        styledFrom = windowStart;
        styledTo = windowEnd;
    }

    /**
     * Find the first and last visible paragraphs, as indexes into all
     * paragraphs. RichTextFX's lastVisibleParToAllParIndex() throws when
     * no paragraphs are visible, which happens briefly mid-scroll while
     * cells are recycled, so the empty case is checked first.
     *
     * @return {first, last}, or null if none are visible right now
     */
    public int[] visibleParagraphRange() {
        if (area.getVisibleParagraphs().isEmpty()) {
            return null;
        }
        int first = area.firstVisibleParToAllParIndex();
        int last = area.lastVisibleParToAllParIndex();
        if (first < 0 || last < 0) {
            return null;
        }
        return new int[] {first, last};
    }

    /**
     * Style the new window and clear what is left of the old one.
     *
     * @param plan        the spans for the new window
     * @param windowStart first offset of the new window
     * @param windowEnd   offset just past the new window
     */
    private void applyPlan(HighlightPlanner.Plan plan, int windowStart, int windowEnd) {
        int length = area.getLength();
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
            area.setStyleSpans(oldStart, toStyleSpans(List.of(), oldStart, oldEnd));
        }
        area.setStyleSpans(applyFrom, toStyleSpans(plan.spans(), applyFrom, applyTo));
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
     * or edits. Queues a refresh only once the viewport nears the edge of
     * the highlighted window, so scrolling within the buffer costs
     * nothing. The refresh runs after the current layout pass, because
     * restyling inside RichTextFX's layout is not safe.
     */
    private void onViewportChanged() {
        if (refreshQueued) {
            return;
        }
        int[] visible = visibleParagraphRange();
        if (visible == null) {
            return;
        }
        int lastParagraph = area.getParagraphs().size() - 1;
        boolean coversTop = windowFirstParagraph <= Math.max(0, visible[0] - MARGIN_PARAGRAPHS);
        boolean coversBottom = windowLastParagraph >= Math.min(lastParagraph, visible[1] + MARGIN_PARAGRAPHS);
        if (coversTop && coversBottom) {
            return;
        }
        refreshQueued = true;
        Platform.runLater(() -> {
            refreshQueued = false;
            refresh();
        });
    }

    /**
     * Reject an index that is neither -1 nor a valid match index.
     *
     * @param positions the matches an index points into
     * @param index     an index, or -1 for none
     * @throws IllegalArgumentException if index is neither -1 nor valid
     */
    private static void checkIndex(MatchPositions positions, int index) {
        if (index < -1 || index >= positions.size()) {
            throw new IllegalArgumentException(
                    "Match index " + index + " is out of range for " + positions.size() + " matches");
        }
    }
}
