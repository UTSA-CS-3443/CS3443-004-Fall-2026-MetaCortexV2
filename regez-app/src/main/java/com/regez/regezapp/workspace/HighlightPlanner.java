/* *************************************************
 *  Purpose: Decides which match highlights to draw
 *           inside a window of the content view, so
 *           the Workspace styles only the text on and
 *           near the visible lines (WS-33). Pure logic
 *           with no JavaFX, so it is unit tested.
 ************************************************* */

package com.regez.regezapp.workspace;

import com.regez.core.matching.MatchPositions;
import java.util.ArrayList;
import java.util.List;

/**
 * Turns match positions into highlight spans and zero-length
 * marker positions for one window of text. The window is a
 * character range [windowStart, windowEnd] of the content.
 *
 * <p>The positions cover every match, not just the 10,000 the
 * matches list stores, so highlights do not stop at the cap (WS-21,
 * WS-33). They must be in Matcher.find() order, as MatchService
 * returns them: sorted by start and non-overlapping. That keeps
 * their end offsets in order too, which the binary search relies on.
 */
public final class HighlightPlanner {

    /**
     * Number of highlight colors that matches rotate through, so
     * neighboring matches do not blend into one block (WS-21). Each
     * has a style class match-0 to match-(N-1) in theme-light.css.
     */
    public static final int MATCH_COLOR_COUNT = 4;

    /** Style class for the selected match (WS-21). */
    public static final String SELECTED_CLASS = "match-selected";

    /**
     * One highlighted run of text.
     *
     * @param start      start offset, inclusive
     * @param end        end offset, exclusive; always greater than start
     * @param styleClass the CSS class to apply
     */
    public record Span(int start, int end, String styleClass) {}

    /** A character range [start, end) of the content. */
    record Range(int start, int end) {}

    /**
     * Move a styled range through an edit. Inserted text is never styled, so
     * the result is the smallest range holding every styled character left.
     *
     * @param range      the styled range before the edit
     * @param position   offset where the edit starts
     * @param removalEnd offset just past the removed text, before the edit
     * @param netLength  inserted length minus removed length
     * @return the styled range after the edit, empty if none of it is left
     */
    static Range rangeAfterEdit(Range range, int position, int removalEnd, int netLength) {
        int start = range.start();
        if (start >= position) {
            // A start inside removed text moves past the replacement, which is unstyled.
            start = Math.max(start, removalEnd) + netLength;
        }
        int end = range.end();
        if (end > position) {
            // An end inside removed text moves back to where the edit began.
            end = (end > removalEnd) ? end + netLength : position;
        }
        return new Range(start, Math.max(start, end));
    }

    /**
     * Everything to draw inside one window.
     *
     * @param spans                highlight runs in text order, clipped
     *                             to the window and never overlapping
     * @param emptyMatchPositions  offsets of zero-length matches in the
     *                             window, in text order (WS-16)
     */
    public record Plan(List<Span> spans, List<Integer> emptyMatchPositions) {}

    private HighlightPlanner() {}

    /**
     * Helper function to determine if two match highlight ranges overlap.
     * Touching ranges count as overlapping.
     *
     * @param firstStart start of the first range (inclusive)
     * @param firstEnd end of the first range (exclusive)
     * @param secondStart start of the second range (inclusive)
     * @param secondEnd end of the second range (exclusive)
     * @return {@code true} if the two ranges overlap, {@code false} otherwise
     */
    static boolean rangesOverlap(int firstStart, int firstEnd, int secondStart, int secondEnd) {
        return firstStart <= secondEnd && secondStart <= firstEnd;
    }

    /**
     * Number each match for color rotation, counting only matches that
     * get a highlight. Zero-length matches are drawn as markers, not
     * highlights, so counting them would skip colors: a* on "ababa"
     * alternates a, empty, a, empty, so the a's would only ever get
     * every other color. Computed once per match result, since the
     * highlighter cannot count what came before its window.
     *
     * @param matches all match positions in Matcher.find() order
     * @return for each match, its position among the non-empty matches,
     *         or -1 for a zero-length match
     * @throws IllegalArgumentException if matches is null
     */
    public static int[] colorOrdinals(MatchPositions matches) {
        if (matches == null) {
            throw new IllegalArgumentException("Matches must not be null");
        }
        int[] ordinals = new int[matches.size()];
        int next = 0;
        for (int i = 0; i < ordinals.length; i++) {
            ordinals[i] = matches.isEmpty(i) ? -1 : next++;
        }
        return ordinals;
    }

    /**
     * Plan the highlights for one window of text.
     *
     * @param matches       all match positions in Matcher.find() order
     * @param colorOrdinals colorOrdinals(matches), computed once per
     *                      match result
     * @param selectedIndex index into matches of the selected match,
     *                      or -1 for none
     * @param windowStart   first character offset of the window
     * @param windowEnd     offset just past the window's last character
     * @return the spans and zero-length marker positions in the window
     * @throws IllegalArgumentException if matches or colorOrdinals is
     *         null, their sizes differ, or the window is negative or
     *         reversed
     */
    public static Plan plan(
            MatchPositions matches, int[] colorOrdinals, int selectedIndex, int windowStart, int windowEnd) {
        if (matches == null) {
            throw new IllegalArgumentException("Matches must not be null");
        }
        if (colorOrdinals == null || colorOrdinals.length != matches.size()) {
            throw new IllegalArgumentException("Color ordinals must have one entry per match");
        }
        if (windowStart < 0 || windowEnd < windowStart) {
            throw new IllegalArgumentException("Invalid window: " + windowStart + ".." + windowEnd);
        }

        List<Span> spans = new ArrayList<>();
        List<Integer> emptyPositions = new ArrayList<>();

        for (int i = firstCandidate(matches, windowStart); i < matches.size(); i++) {
            int matchStart = matches.getStart(i);
            if (matchStart > windowEnd) {
                break;
            }
            if (matches.isEmpty(i)) {
                // A marker sits between characters, so one at either edge
                // of the window still belongs to it.
                if (matchStart >= windowStart) {
                    emptyPositions.add(matchStart);
                }
                continue;
            }
            int start = Math.max(matchStart, windowStart);
            int end = Math.min(matches.getEnd(i), windowEnd);
            if (start < end) {
                String styleClass = (i == selectedIndex) ? SELECTED_CLASS : matchClass(colorOrdinals[i]);
                spans.add(new Span(start, end, styleClass));
            }
        }
        return new Plan(List.copyOf(spans), List.copyOf(emptyPositions));
    }

    /**
     * Plan the highlights for one window of a view whose text differs from
     * the text the matches ran on. The window and the returned spans and
     * marker positions are in view offsets; matches are in source offsets.
     * A span that shrinks to nothing in the view (a match on only the \r
     * of a \r\n) is dropped.
     *
     * @param matches       all match positions in Matcher.find() order,
     *                      in source offsets
     * @param colorOrdinals colorOrdinals(matches)
     * @param selectedIndex index into matches of the selected match, or -1
     * @param windowStart   first view offset of the window
     * @param windowEnd     view offset just past the window's last character
     * @param mapping       converts between source and view offsets
     * @return the spans and zero-length marker positions in the window, in
     *         view offsets
     * @throws IllegalArgumentException as the five-argument plan() does,
     *         or if mapping is null
     */
    public static Plan plan(
            MatchPositions matches,
            int[] colorOrdinals,
            int selectedIndex,
            int windowStart,
            int windowEnd,
            OffsetMapping mapping) {
        if (mapping == null) {
            throw new IllegalArgumentException("Mapping must not be null");
        }
        if (mapping == OffsetMapping.IDENTITY) {
            return plan(matches, colorOrdinals, selectedIndex, windowStart, windowEnd);
        }
        Plan sourcePlan =
                plan(matches, colorOrdinals, selectedIndex, mapping.toSource(windowStart), mapping.toSource(windowEnd));
        List<Span> spans = new ArrayList<>(sourcePlan.spans().size());
        for (Span span : sourcePlan.spans()) {
            int start = mapping.toView(span.start());
            int end = mapping.toView(span.end());
            if (start < end) {
                spans.add(new Span(start, end, span.styleClass()));
            }
        }
        List<Integer> emptyPositions =
                new ArrayList<>(sourcePlan.emptyMatchPositions().size());
        for (int position : sourcePlan.emptyMatchPositions()) {
            emptyPositions.add(mapping.toView(position));
        }
        return new Plan(List.copyOf(spans), List.copyOf(emptyPositions));
    }

    /**
     * Find the match with an exact range, such as one chosen in the
     * Matches panel, so it can be selected among all matches.
     *
     * @param matches all match positions in Matcher.find() order
     * @param start   start offset of the match
     * @param end     end offset of the match; equal to start for a
     *                zero-length match
     * @return the index of the match with that range, or -1 if none
     * @throws IllegalArgumentException if matches is null
     */
    public static int indexOf(MatchPositions matches, int start, int end) {
        if (matches == null) {
            throw new IllegalArgumentException("Matches must not be null");
        }
        // firstCandidate can land on an earlier match that ends exactly at
        // start, so scan forward until matches start past it.
        for (int i = firstCandidate(matches, start); i < matches.size() && matches.getStart(i) <= start; i++) {
            if (matches.getStart(i) == start && matches.getEnd(i) == end) {
                return i;
            }
        }
        return -1;
    }

    /**
     * The style class for an unselected match. The color comes from the
     * match's position among all highlighted matches, not in the window,
     * so a match keeps its color while scrolling.
     *
     * @param colorOrdinal the match's entry from colorOrdinals()
     * @return match-0 to match-(MATCH_COLOR_COUNT - 1)
     */
    public static String matchClass(int colorOrdinal) {
        return "match-" + (colorOrdinal % MATCH_COLOR_COUNT);
    }

    /**
     * Find the match at a caret position, so placing the caret in a
     * match selects it (WS-21). A match contains the position if it
     * starts at or before it and ends after it. A caret just past a
     * match's last character also counts, unless another match starts
     * there, since the caret then sits inside that one. Zero-length
     * matches are never found this way; they have no characters to
     * place the caret in.
     *
     * @param matches  all match positions in Matcher.find() order
     * @param position caret offset in the text
     * @return the index of the match at position, or -1 if none
     */
    public static int matchIndexAt(MatchPositions matches, int position) {
        // First match ending after position. It is the only one that can
        // contain position, since matches do not overlap.
        int index = firstCandidate(matches, position + 1);
        if (index < matches.size() && matches.getStart(index) <= position) {
            return index;
        }
        // Otherwise, a non-empty match ending exactly at position. Skip any
        // zero-length match sitting at the same spot.
        for (int i = index - 1; i >= 0 && matches.getEnd(i) == position; i--) {
            if (!matches.isEmpty(i)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Binary search for the first match that could reach the window:
     * the first whose end is at or after windowStart.
     *
     * @param matches     all match positions in Matcher.find() order
     * @param windowStart first character offset of the window
     * @return that match's index, or matches.size() if none
     */
    static int firstCandidate(MatchPositions matches, int windowStart) {
        int low = 0;
        int high = matches.size();
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (matches.getEnd(mid) < windowStart) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }
}
