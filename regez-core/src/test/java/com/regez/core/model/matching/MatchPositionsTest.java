package com.regez.core.model.matching;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Purpose: Tests MatchPositions, which holds every match's
 *          offsets so highlights can go past the 10,000-match
 *          list cap (WS-21, WS-33).
 */
class MatchPositionsTest {

    @Test
    void emptyHasNoMatches() {
        assertEquals(0, MatchPositions.empty().size());
    }

    @Test
    void ofCopiesOffsetsInOrder() {
        MatchPositions positions = MatchPositions.of(
                List.of(new MatchInfo(0, 0, "(empty match)"), new MatchInfo(1, 3, "aa"), new MatchInfo(3, 3, "")));

        assertEquals(3, positions.size());
        assertTrue(positions.isEmpty(0));
        assertEquals(1, positions.getStart(1));
        assertEquals(3, positions.getEnd(1));
        assertFalse(positions.isEmpty(1));
        assertEquals(3, positions.getStart(2));
        assertTrue(positions.isEmpty(2));
    }

    @Test
    void ofRejectsOverlappingOrUnsortedMatches() {
        assertThrows(
                IllegalArgumentException.class,
                () -> MatchPositions.of(List.of(new MatchInfo(0, 3, "aaa"), new MatchInfo(2, 4, "aa"))));
        assertThrows(
                IllegalArgumentException.class,
                () -> MatchPositions.of(List.of(new MatchInfo(5, 6, "a"), new MatchInfo(1, 2, "a"))));
    }

    @Test
    void ofRejectsNull() {
        assertThrows(IllegalArgumentException.class, () -> MatchPositions.of(null));
        assertThrows(
                IllegalArgumentException.class, () -> MatchPositions.of(Arrays.asList(new MatchInfo(0, 1, "a"), null)));
    }

    @Test
    void outOfRangeIndexThrows() {
        MatchPositions positions = MatchPositions.of(List.of(new MatchInfo(0, 1, "a")));

        assertThrows(IndexOutOfBoundsException.class, () -> positions.getStart(1));
        assertThrows(IndexOutOfBoundsException.class, () -> positions.getEnd(-1));
    }
}
