/* *************************************************
 *  Purpose: Tests HighlightPlanner's window clipping,
 *           rotating match colors, selected-match
 *           styling, zero-length marker positions,
 *           binary search, range overlap, moving the
 *           styled range through edits, planning
 *           through an offset mapping, and finding a
 *           match by its range.
 ************************************************* */

package com.regez.regezapp.workspace;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.matching.MatchInfo;
import com.regez.core.matching.MatchPositions;
import com.regez.regezapp.workspace.HighlightPlanner.Plan;
import com.regez.regezapp.workspace.HighlightPlanner.Range;
import com.regez.regezapp.workspace.HighlightPlanner.Span;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class HighlightPlannerTest {

    private static final String SELECTED = HighlightPlanner.SELECTED_CLASS;

    /** Build a non-empty match covering [start, end). */
    private static MatchInfo match(int start, int end) {
        return new MatchInfo(start, end, "x".repeat(end - start));
    }

    /** Build a zero-length match at position. */
    private static MatchInfo empty(int position) {
        return new MatchInfo(position, position, "(empty match)");
    }

    /** The expected color class for the highlighted match with this color ordinal. */
    private static String color(int colorOrdinal) {
        return HighlightPlanner.matchClass(colorOrdinal);
    }

    /** The positions of these matches, as MatchService records them. */
    private static MatchPositions positions(List<MatchInfo> matches) {
        return MatchPositions.of(matches);
    }

    /** Plan with color ordinals computed from the matches, as the controller does. */
    private static Plan plan(List<MatchInfo> matches, int selectedIndex, int windowStart, int windowEnd) {
        MatchPositions positions = positions(matches);
        return HighlightPlanner.plan(
                positions, HighlightPlanner.colorOrdinals(positions), selectedIndex, windowStart, windowEnd);
    }

    /** Move a range through replacing [position, removalEnd) with insertedLength characters. */
    private static Range edit(Range range, int position, int removalEnd, int insertedLength) {
        int netLength = insertedLength - (removalEnd - position);
        return HighlightPlanner.rangeAfterEdit(range, position, removalEnd, netLength);
    }

    /** Verify no matches produces an empty plan. */
    @Test
    void noMatchesGivesEmptyPlan() {
        Plan plan = plan(List.of(), -1, 0, 100);
        assertTrue(plan.spans().isEmpty());
        assertTrue(plan.emptyMatchPositions().isEmpty());
    }

    /** Verify matches fully inside the window are kept whole. */
    @Test
    void matchesInsideWindowAreKeptWhole() {
        Plan plan = plan(List.of(match(2, 5), match(10, 12)), -1, 0, 100);
        assertEquals(List.of(new Span(2, 5, color(0)), new Span(10, 12, color(1))), plan.spans());
    }

    /** Verify matches crossing either window edge are clipped to it. */
    @Test
    void matchesCrossingEdgesAreClipped() {
        Plan plan = plan(List.of(match(5, 15), match(45, 60)), -1, 10, 50);
        assertEquals(List.of(new Span(10, 15, color(0)), new Span(45, 50, color(1))), plan.spans());
    }

    /** Verify a match spanning the whole window becomes one window-sized span. */
    @Test
    void matchCoveringWindowFillsIt() {
        Plan plan = plan(List.of(match(0, 1000)), -1, 200, 300);
        assertEquals(List.of(new Span(200, 300, color(0))), plan.spans());
    }

    /** Verify matches outside the window, including ones touching its edges, are skipped. */
    @Test
    void matchesOutsideWindowAreSkipped() {
        List<MatchInfo> matches = List.of(match(0, 5), match(5, 10), match(20, 25), match(30, 40));
        Plan plan = plan(matches, -1, 10, 30);
        assertEquals(List.of(new Span(20, 25, color(2))), plan.spans());
    }

    /** Verify adjacent matches stay as separate spans in different colors. */
    @Test
    void adjacentMatchesStaySeparate() {
        Plan plan = plan(List.of(match(0, 3), match(3, 6)), -1, 0, 10);
        assertEquals(List.of(new Span(0, 3, color(0)), new Span(3, 6, color(1))), plan.spans());
        assertNotEquals(plan.spans().get(0).styleClass(), plan.spans().get(1).styleClass());
    }

    /** Verify colors rotate through match-0 to match-3 and then repeat. */
    @Test
    void colorsRotateByMatchNumber() {
        List<MatchInfo> matches = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            matches.add(match(i, i + 1));
        }
        Plan plan = plan(matches, -1, 0, 6);
        List<String> classes = plan.spans().stream().map(Span::styleClass).toList();
        assertEquals(List.of("match-0", "match-1", "match-2", "match-3", "match-0", "match-1"), classes);
    }

    /** Verify zero-length matches do not use up colors, so a* on "ababababa" shows all four. */
    @Test
    void emptyMatchesDoNotSkipColors() {
        // What a* finds in "ababababa": a, empty, a, empty, a, empty, a, empty, a, then empty at the end
        List<MatchInfo> matches = List.of(
                match(0, 1),
                empty(1),
                match(2, 3),
                empty(3),
                match(4, 5),
                empty(5),
                match(6, 7),
                empty(7),
                match(8, 9),
                empty(9));
        Plan plan = plan(matches, -1, 0, 9);
        List<String> classes = plan.spans().stream().map(Span::styleClass).toList();
        assertEquals(List.of("match-0", "match-1", "match-2", "match-3", "match-0"), classes);
    }

    /** Verify color ordinals count only non-empty matches and mark empty ones -1. */
    @Test
    void colorOrdinalsSkipEmptyMatches() {
        List<MatchInfo> matches = List.of(empty(0), match(1, 3), empty(3), match(4, 6), match(6, 7), empty(7));
        assertArrayEquals(new int[] {-1, 0, -1, 1, 2, -1}, HighlightPlanner.colorOrdinals(positions(matches)));
        assertArrayEquals(new int[0], HighlightPlanner.colorOrdinals(MatchPositions.empty()));
    }

    /** Verify a match keeps its color when the window moves, as when scrolling. */
    @Test
    void colorDoesNotDependOnWindow() {
        List<MatchInfo> matches = List.of(match(0, 2), match(10, 12), match(20, 22));
        Plan whole = plan(matches, -1, 0, 30);
        Plan scrolled = plan(matches, -1, 15, 30);
        assertEquals(whole.spans().get(2), scrolled.spans().get(0));
        assertEquals(color(2), scrolled.spans().get(0).styleClass());
    }

    /** Verify only the selected match gets the selected class. */
    @Test
    void selectedMatchGetsSelectedClass() {
        List<MatchInfo> matches = List.of(match(0, 2), match(4, 6), match(8, 10));
        Plan plan = plan(matches, 1, 0, 20);
        assertEquals(
                List.of(new Span(0, 2, color(0)), new Span(4, 6, SELECTED), new Span(8, 10, color(2))), plan.spans());
    }

    /** Verify a selected index outside the window changes nothing inside it. */
    @Test
    void selectedMatchOutsideWindowIsIgnored() {
        List<MatchInfo> matches = List.of(match(0, 2), match(50, 52));
        Plan plan = plan(matches, 0, 40, 60);
        assertEquals(List.of(new Span(50, 52, color(1))), plan.spans());
    }

    /** Verify zero-length matches become marker positions, not spans. */
    @Test
    void emptyMatchesBecomeMarkerPositions() {
        // What a* finds in "baab": [0,0], [1,3], [3,3], [4,4]
        List<MatchInfo> matches = List.of(empty(0), match(1, 3), empty(3), empty(4));
        Plan plan = plan(matches, -1, 0, 4);
        // The first highlighted match gets the first color; the empty match before it does not count.
        assertEquals(List.of(new Span(1, 3, color(0))), plan.spans());
        assertEquals(List.of(0, 3, 4), plan.emptyMatchPositions());
    }

    /** Verify markers on either window edge are kept and those outside are dropped. */
    @Test
    void emptyMatchesOnWindowEdgesAreKept() {
        List<MatchInfo> matches = List.of(empty(4), empty(5), empty(8), empty(10), empty(11));
        Plan plan = plan(matches, -1, 5, 10);
        assertEquals(List.of(5, 8, 10), plan.emptyMatchPositions());
    }

    /** Verify a marker at the very end of the text, after the last character, is kept. */
    @Test
    void emptyMatchAtEndOfTextIsKept() {
        // a* on "aaa": one match covering the text, then an empty match at its end
        Plan plan = plan(List.of(match(0, 3), empty(3)), -1, 0, 3);
        assertEquals(List.of(new Span(0, 3, color(0))), plan.spans());
        assertEquals(List.of(3), plan.emptyMatchPositions());
    }

    /** Verify an empty window inside a match produces nothing to style. */
    @Test
    void emptyWindowProducesNoSpans() {
        Plan plan = plan(List.of(match(0, 10)), -1, 5, 5);
        assertTrue(plan.spans().isEmpty());
    }

    /** Verify the binary search finds the window in a capped list of 10,000 matches. */
    @Test
    void windowInLargeMatchListIsFound() {
        List<MatchInfo> matches = new ArrayList<>();
        for (int i = 0; i < 10_000; i++) {
            matches.add(match(i * 10, i * 10 + 3));
        }
        Plan plan = plan(matches, 5_001, 50_000, 50_100);
        assertEquals(10, plan.spans().size());
        assertEquals(new Span(50_000, 50_003, color(5_000)), plan.spans().get(0));
        assertEquals(new Span(50_010, 50_013, SELECTED), plan.spans().get(1));
        assertEquals(new Span(50_090, 50_093, color(5_009)), plan.spans().get(9));
    }

    /**
     * Verify matches past the 10,000 the list stores are still planned,
     * keep their colors, can be selected, and can be found by the caret
     * (WS-21, WS-33).
     */
    @Test
    void matchesPastListCapAreHighlighted() {
        List<MatchInfo> matches = new ArrayList<>();
        for (int i = 0; i < 50_000; i++) {
            matches.add(match(i * 10, i * 10 + 3));
        }
        MatchPositions all = positions(matches);
        int[] ordinals = HighlightPlanner.colorOrdinals(all);

        Plan plan = HighlightPlanner.plan(all, ordinals, 40_001, 400_000, 400_100);
        assertEquals(10, plan.spans().size());
        assertEquals(new Span(400_000, 400_003, color(40_000)), plan.spans().get(0));
        assertEquals(new Span(400_010, 400_013, SELECTED), plan.spans().get(1));

        Plan end = HighlightPlanner.plan(all, ordinals, -1, 499_990, 499_993);
        assertEquals(List.of(new Span(499_990, 499_993, color(49_999))), end.spans());
        assertEquals(49_999, HighlightPlanner.matchIndexAt(all, 499_991));
    }

    /** Verify a caret inside a match, at its start, or just past its end finds it. */
    @Test
    void matchIndexAtFindsContainingMatch() {
        List<MatchInfo> matches = List.of(match(2, 5), match(10, 12));
        assertEquals(0, HighlightPlanner.matchIndexAt(positions(matches), 2));
        assertEquals(0, HighlightPlanner.matchIndexAt(positions(matches), 4));
        assertEquals(0, HighlightPlanner.matchIndexAt(positions(matches), 5));
        assertEquals(1, HighlightPlanner.matchIndexAt(positions(matches), 11));
    }

    /** Verify a caret outside every match finds nothing. */
    @Test
    void matchIndexAtOutsideMatchesIsNone() {
        List<MatchInfo> matches = List.of(match(2, 5), match(10, 12));
        assertEquals(-1, HighlightPlanner.matchIndexAt(positions(matches), 0));
        assertEquals(-1, HighlightPlanner.matchIndexAt(positions(matches), 7));
        assertEquals(-1, HighlightPlanner.matchIndexAt(positions(matches), 50));
        assertEquals(-1, HighlightPlanner.matchIndexAt(MatchPositions.empty(), 0));
    }

    /** Verify a caret between adjacent matches picks the one it sits inside. */
    @Test
    void matchIndexAtBoundaryPrefersLaterMatch() {
        List<MatchInfo> matches = List.of(match(0, 3), match(3, 6));
        assertEquals(1, HighlightPlanner.matchIndexAt(positions(matches), 3));
        assertEquals(1, HighlightPlanner.matchIndexAt(positions(matches), 6));
    }

    /** Verify zero-length matches are skipped, even one at a match's end. */
    @Test
    void matchIndexAtSkipsEmptyMatches() {
        // What a* finds in "aab": [0,2], [2,2], [3,3]
        List<MatchInfo> matches = List.of(match(0, 2), empty(2), empty(3));
        assertEquals(0, HighlightPlanner.matchIndexAt(positions(matches), 2));
        assertEquals(-1, HighlightPlanner.matchIndexAt(positions(matches), 3));
    }

    /** Verify firstCandidate at both ends of the list. */
    @Test
    void firstCandidateHandlesListEnds() {
        List<MatchInfo> matches = List.of(match(10, 20), match(30, 40));
        assertEquals(0, HighlightPlanner.firstCandidate(positions(matches), 0));
        assertEquals(1, HighlightPlanner.firstCandidate(positions(matches), 25));
        assertEquals(2, HighlightPlanner.firstCandidate(positions(matches), 41));
        assertEquals(0, HighlightPlanner.firstCandidate(MatchPositions.empty(), 0));
    }

    /** Verify partly overlapping ranges overlap, whichever comes first. */
    @Test
    void partlyOverlappingRangesOverlap() {
        assertTrue(HighlightPlanner.rangesOverlap(0, 10, 5, 15));
        assertTrue(HighlightPlanner.rangesOverlap(5, 15, 0, 10));
    }

    /** Verify a range inside another, or identical to it, overlaps it. */
    @Test
    void nestedAndIdenticalRangesOverlap() {
        assertTrue(HighlightPlanner.rangesOverlap(0, 100, 20, 30));
        assertTrue(HighlightPlanner.rangesOverlap(20, 30, 0, 100));
        assertTrue(HighlightPlanner.rangesOverlap(20, 30, 20, 30));
    }

    /** Verify ranges sharing only an edge count as overlapping, so they restyle in one call. */
    @Test
    void touchingRangesOverlap() {
        assertTrue(HighlightPlanner.rangesOverlap(0, 10, 10, 20));
        assertTrue(HighlightPlanner.rangesOverlap(10, 20, 0, 10));
    }

    /** Verify ranges with a gap, even of one character, do not overlap in either direction. */
    @Test
    void separateRangesDoNotOverlap() {
        assertFalse(HighlightPlanner.rangesOverlap(0, 10, 11, 20));
        assertFalse(HighlightPlanner.rangesOverlap(11, 20, 0, 10));
        // A jump from the top of a 2 MB file to the bottom, and back
        assertFalse(HighlightPlanner.rangesOverlap(0, 50_000, 1_950_000, 2_000_000));
        assertFalse(HighlightPlanner.rangesOverlap(1_950_000, 2_000_000, 0, 50_000));
    }

    /** Verify an empty range, as before the first highlight, overlaps only where it sits. */
    @Test
    void emptyRangeOverlapsOnlyAtItsPosition() {
        assertTrue(HighlightPlanner.rangesOverlap(0, 0, 0, 10));
        assertTrue(HighlightPlanner.rangesOverlap(5, 5, 0, 10));
        assertTrue(HighlightPlanner.rangesOverlap(0, 0, 0, 0));
        assertFalse(HighlightPlanner.rangesOverlap(0, 0, 5, 10));
        assertFalse(HighlightPlanner.rangesOverlap(11, 11, 0, 10));
    }

    /** Verify edits before the range shift it without changing its length. */
    @Test
    void editBeforeRangeShiftsIt() {
        Range range = new Range(100, 200);
        assertEquals(new Range(105, 205), edit(range, 10, 10, 5));
        assertEquals(new Range(95, 195), edit(range, 10, 15, 0));
        assertEquals(new Range(100, 200), edit(range, 10, 15, 5));
    }

    /** Verify edits after the range leave it alone. */
    @Test
    void editAfterRangeLeavesIt() {
        Range range = new Range(100, 200);
        assertEquals(range, edit(range, 250, 250, 5));
        assertEquals(range, edit(range, 250, 260, 0));
        assertEquals(range, edit(range, 250, 260, 30));
    }

    /** Verify edits inside the range grow or shrink it, since highlights remain on both sides. */
    @Test
    void editInsideRangeResizesIt() {
        Range range = new Range(100, 200);
        assertEquals(new Range(100, 205), edit(range, 150, 150, 5));
        assertEquals(new Range(100, 190), edit(range, 150, 160, 0));
        assertEquals(new Range(100, 220), edit(range, 150, 160, 30));
    }

    /** Verify text inserted at either edge is left out, since it is never highlighted. */
    @Test
    void insertAtRangeEdgeIsLeftOut() {
        Range range = new Range(100, 200);
        assertEquals(new Range(105, 205), edit(range, 100, 100, 5));
        assertEquals(range, edit(range, 200, 200, 5));
    }

    /** Verify replacing across or from the range's start leaves the new text out. */
    @Test
    void replaceAtRangeStartLeavesOutNewText() {
        Range range = new Range(100, 200);
        assertEquals(new Range(1_050, 1_100), edit(range, 50, 150, 1_000));
        assertEquals(new Range(1_100, 1_150), edit(range, 100, 150, 1_000));
        assertEquals(new Range(50, 100), edit(range, 50, 150, 0));
    }

    /** Verify replacing across or up to the range's end leaves the new text out. */
    @Test
    void replaceAtRangeEndLeavesOutNewText() {
        Range range = new Range(100, 200);
        assertEquals(new Range(100, 150), edit(range, 150, 250, 1_000));
        assertEquals(new Range(100, 150), edit(range, 150, 200, 1_000));
        assertEquals(new Range(100, 150), edit(range, 150, 250, 0));
    }

    /** Verify replacing the whole range empties it, as when loading over highlighted text. */
    @Test
    void replaceWholeRangeEmptiesIt() {
        assertEquals(new Range(2_000_000, 2_000_000), edit(new Range(0, 500), 0, 500, 2_000_000));
        assertEquals(new Range(80, 80), edit(new Range(100, 200), 50, 250, 30));
        assertEquals(new Range(50, 50), edit(new Range(100, 200), 50, 250, 0));
    }

    /** Verify an empty range stays empty, as when pasting into an empty editor. */
    @Test
    void emptyRangeStaysEmpty() {
        assertEquals(new Range(2_000_000, 2_000_000), edit(new Range(0, 0), 0, 0, 2_000_000));
        assertEquals(new Range(10, 10), edit(new Range(10, 10), 20, 25, 3));
    }

    /**
     * Verify every possible edit of a short text against a model that
     * moves each styled character on its own: none may be lost, and the
     * range may be no wider than the characters left.
     */
    @Test
    void rangeAfterEditIsSmallestSafeRange() {
        int length = 8;
        for (int from = 0; from <= length; from++) {
            for (int to = from; to <= length; to++) {
                for (int position = 0; position <= length; position++) {
                    for (int removalEnd = position; removalEnd <= length; removalEnd++) {
                        for (int inserted = 0; inserted <= 3; inserted++) {
                            List<Integer> styled = new ArrayList<>();
                            for (int i = from; i < to; i++) {
                                if (i < position) {
                                    styled.add(i);
                                } else if (i >= removalEnd) {
                                    styled.add(i - removalEnd + position + inserted);
                                }
                            }
                            Range actual = edit(new Range(from, to), position, removalEnd, inserted);
                            String context = String.format(
                                    "[%d, %d) after replacing [%d, %d) with %d characters gave %s",
                                    from, to, position, removalEnd, inserted, actual);

                            int newLength = length - (removalEnd - position) + inserted;
                            assertTrue(actual.start() >= 0 && actual.end() <= newLength, context);
                            if (styled.isEmpty()) {
                                assertEquals(actual.start(), actual.end(), context);
                            } else {
                                Range expected = new Range(styled.get(0), styled.get(styled.size() - 1) + 1);
                                assertEquals(expected, actual, context);
                            }
                        }
                    }
                }
            }
        }
    }

    /** Verify invalid arguments are rejected. */
    @Test
    void invalidArgumentsThrow() {
        int[] none = new int[0];
        assertThrows(IllegalArgumentException.class, () -> HighlightPlanner.plan(null, none, -1, 0, 10));
        MatchPositions noMatches = MatchPositions.empty();
        MatchPositions oneMatch = positions(List.of(match(0, 1)));
        assertThrows(IllegalArgumentException.class, () -> HighlightPlanner.plan(noMatches, null, -1, 0, 10));
        assertThrows(IllegalArgumentException.class, () -> HighlightPlanner.plan(oneMatch, none, -1, 0, 10));
        assertThrows(IllegalArgumentException.class, () -> HighlightPlanner.plan(noMatches, none, -1, -1, 10));
        assertThrows(IllegalArgumentException.class, () -> HighlightPlanner.plan(noMatches, none, -1, 10, 5));
        assertThrows(IllegalArgumentException.class, () -> HighlightPlanner.colorOrdinals(null));
    }

    /**
     * A mapping for a source text with one \r\n starting at crlfStart,
     * which the view stores as a single \n.
     */
    private static OffsetMapping crlfAt(int crlfStart) {
        return new OffsetMapping() {
            @Override
            public int toView(int sourceOffset) {
                return sourceOffset > crlfStart ? sourceOffset - 1 : sourceOffset;
            }

            @Override
            public int toSource(int viewOffset) {
                return viewOffset > crlfStart ? viewOffset + 1 : viewOffset;
            }
        };
    }

    /** Plan through a mapping, with color ordinals computed from the matches. */
    private static Plan mappedPlan(
            List<MatchInfo> matches, int selectedIndex, int windowStart, int windowEnd, OffsetMapping mapping) {
        MatchPositions positions = positions(matches);
        return HighlightPlanner.plan(
                positions, HighlightPlanner.colorOrdinals(positions), selectedIndex, windowStart, windowEnd, mapping);
    }

    @Test
    void mappedPlanShiftsMatchesAfterALineBreak() {
        // Source "ab\r\ncd", view "ab\ncd".
        Plan result = mappedPlan(List.of(match(0, 2), match(4, 6)), -1, 0, 5, crlfAt(2));
        assertEquals(List.of(new Span(0, 2, color(0)), new Span(3, 5, color(1))), result.spans());
    }

    @Test
    void mappedPlanKeepsBreakMatchAndDropsCarriageReturnOnly() {
        // "\r\n" becomes the view's \n; a lone "\r" has no character in the view.
        assertEquals(
                List.of(new Span(2, 3, color(0))),
                mappedPlan(List.of(match(2, 4)), -1, 0, 5, crlfAt(2)).spans());
        assertEquals(
                List.of(), mappedPlan(List.of(match(2, 3)), -1, 0, 5, crlfAt(2)).spans());
    }

    @Test
    void mappedPlanMapsMarkersAndKeepsSelection() {
        Plan result = mappedPlan(List.of(match(0, 2), empty(4), match(4, 6)), 2, 0, 5, crlfAt(2));
        assertEquals(List.of(new Span(0, 2, color(0)), new Span(3, 5, SELECTED)), result.spans());
        assertEquals(List.of(3), result.emptyMatchPositions());
    }

    @Test
    void mappedPlanClipsToTheMappedWindow() {
        // View window [3, 4) is source [4, 5): only the "c" of "cd".
        Plan result = mappedPlan(List.of(match(0, 2), match(4, 6)), -1, 3, 4, crlfAt(2));
        assertEquals(List.of(new Span(3, 4, color(1))), result.spans());
    }

    @Test
    void identityMappingPlansLikeThePlainOverload() {
        List<MatchInfo> matches = List.of(match(1, 3), empty(5), match(6, 9));
        assertEquals(plan(matches, 2, 0, 10), mappedPlan(matches, 2, 0, 10, OffsetMapping.IDENTITY));
    }

    @Test
    void indexOfFindsTheMatchWithThatRange() {
        MatchPositions matches = positions(List.of(match(0, 2), empty(2), match(5, 8)));
        assertEquals(0, HighlightPlanner.indexOf(matches, 0, 2));
        assertEquals(1, HighlightPlanner.indexOf(matches, 2, 2));
        assertEquals(2, HighlightPlanner.indexOf(matches, 5, 8));
    }

    @Test
    void indexOfWithoutThatRangeIsNone() {
        MatchPositions matches = positions(List.of(match(0, 2), match(5, 8)));
        assertEquals(-1, HighlightPlanner.indexOf(matches, 0, 1));
        assertEquals(-1, HighlightPlanner.indexOf(matches, 3, 4));
        assertEquals(-1, HighlightPlanner.indexOf(matches, -1, -1));
        assertEquals(-1, HighlightPlanner.indexOf(MatchPositions.empty(), 0, 2));
    }

    @Test
    void mappedPlanAndIndexOfRejectNulls() {
        MatchPositions oneMatch = positions(List.of(match(0, 1)));
        int[] ordinals = HighlightPlanner.colorOrdinals(oneMatch);
        assertThrows(IllegalArgumentException.class, () -> HighlightPlanner.plan(oneMatch, ordinals, -1, 0, 1, null));
        assertThrows(IllegalArgumentException.class, () -> HighlightPlanner.indexOf(null, 0, 1));
    }
}
