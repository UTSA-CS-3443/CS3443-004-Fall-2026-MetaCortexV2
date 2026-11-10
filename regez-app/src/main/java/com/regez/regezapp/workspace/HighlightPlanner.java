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
     * Plan the highlights for one window of text.
     *
     * @param matches       stored matches in Matcher.find() order
     * @param selectedIndex index into matches of the selected match,
     *                      or -1 for none
     * @param windowStart   first character offset of the window
     * @param windowEnd     offset just past the window's last character
     * @return the spans and zero-length marker positions in the window
     * @throws IllegalArgumentException if matches is null or the
     *         window is negative or reversed
     */
    public static Plan plan(List<MatchInfo> matches, int selectedIndex, int windowStart, int windowEnd) {
        if (matches == null) {
            throw new IllegalArgumentException("Matches must not be null");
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
                String styleClass = (i == selectedIndex) ? SELECTED_CLASS : matchClass(i);
                spans.add(new Span(start, end, styleClass));
            }
        }
        return new Plan(List.copyOf(spans), List.copyOf(emptyPositions));
    }

    /**
     * The style class for an unselected match. The color comes from the
     * match's index in the whole list, not in the window, so a match
     * keeps its color while scrolling.
     *
     * @param matchIndex index of the match in the stored matches
     * @return match-0 to match-(MATCH_COLOR_COUNT - 1)
     */
    public static String matchClass(int matchIndex) {
        return "match-" + (matchIndex % MATCH_COLOR_COUNT);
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
