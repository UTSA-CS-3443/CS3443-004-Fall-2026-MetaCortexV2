/* *************************************************
 *  Purpose: Decides which match highlights to draw
 *           inside a window of the content view, so
 *           the Workspace styles only the text on and
 *           near the visible lines (WS-33). Pure logic
 *           with no JavaFX, so it is unit tested.
 ************************************************* */

package com.regez.regezapp.workspace;

import com.regez.core.matching.MatchInfo;
import java.util.ArrayList;
import java.util.List;

/**
 * Turns the stored matches into highlight spans and zero-length
 * marker positions for one window of text. The window is a
 * character range [windowStart, windowEnd] of the content.
 *
 * <p>Matches must be in Matcher.find() order, as MatchService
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
     * Number each match for color rotation, counting only matches that
     * get a highlight. Zero-length matches are drawn as markers, not
     * highlights, so counting them would skip colors: a* on "ababa"
     * alternates a, empty, a, empty, so the a's would only ever get
     * every other color. Computed once per match result, since the
     * highlighter cannot count what came before its window.
     *
     * @param matches stored matches in Matcher.find() order
     * @return for each match, its position among the non-empty matches,
     *         or -1 for a zero-length match
     * @throws IllegalArgumentException if matches is null
     */
    public static int[] colorOrdinals(List<MatchInfo> matches) {
        if (matches == null) {
            throw new IllegalArgumentException("Matches must not be null");
        }
        int[] ordinals = new int[matches.size()];
        int next = 0;
        for (int i = 0; i < ordinals.length; i++) {
            ordinals[i] = matches.get(i).isEmpty() ? -1 : next++;
        }
        return ordinals;
    }

    /**
     * Plan the highlights for one window of text.
     *
     * @param matches       stored matches in Matcher.find() order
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
            List<MatchInfo> matches, int[] colorOrdinals, int selectedIndex, int windowStart, int windowEnd) {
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
            MatchInfo match = matches.get(i);
            if (match.getStart() > windowEnd) {
                break;
            }
            if (match.isEmpty()) {
                // A marker sits between characters, so one at either edge
                // of the window still belongs to it.
                if (match.getStart() >= windowStart) {
                    emptyPositions.add(match.getStart());
                }
                continue;
            }
            int start = Math.max(match.getStart(), windowStart);
            int end = Math.min(match.getEnd(), windowEnd);
            if (start < end) {
                String styleClass = (i == selectedIndex) ? SELECTED_CLASS : matchClass(colorOrdinals[i]);
                spans.add(new Span(start, end, styleClass));
            }
        }
        return new Plan(List.copyOf(spans), List.copyOf(emptyPositions));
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
     * @param matches  stored matches in Matcher.find() order
     * @param position caret offset in the text
     * @return the index of the match at position, or -1 if none
     */
    public static int matchIndexAt(List<MatchInfo> matches, int position) {
        // First match ending after position. It is the only one that can
        // contain position, since matches do not overlap.
        int index = firstCandidate(matches, position + 1);
        if (index < matches.size() && matches.get(index).getStart() <= position) {
            return index;
        }
        // Otherwise, a non-empty match ending exactly at position. Skip any
        // zero-length match sitting at the same spot.
        for (int i = index - 1; i >= 0 && matches.get(i).getEnd() == position; i--) {
            if (!matches.get(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Binary search for the first match that could reach the window:
     * the first whose end is at or after windowStart.
     *
     * @param matches     stored matches in Matcher.find() order
     * @param windowStart first character offset of the window
     * @return that match's index, or matches.size() if none
     */
    static int firstCandidate(List<MatchInfo> matches, int windowStart) {
        int low = 0;
        int high = matches.size();
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (matches.get(mid).getEnd() < windowStart) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }
}
