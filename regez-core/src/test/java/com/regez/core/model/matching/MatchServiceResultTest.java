package com.regez.core.model.matching;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Purpose: Tests that isSuccess() is true only for results that
 *          ran to completion, so callers cannot mistake a warning
 *          or cancelled result for "no matches".
 */
class MatchServiceResultTest {

    @Test
    void successResultIsSuccess() {
        assertTrue(MatchServiceResult.success(List.of(), 0).isSuccess());
    }

    @Test
    void emptyResultIsSuccess() {
        assertTrue(MatchServiceResult.empty().isSuccess());
    }

    @Test
    void errorResultIsNotSuccess() {
        assertFalse(MatchServiceResult.error("Unclosed character class", 3).isSuccess());
    }

    @Test
    void warningResultIsNotSuccess() {
        MatchServiceResult result = MatchServiceResult.warning("too slow");

        assertFalse(result.isError());
        assertFalse(result.isSuccess());
    }

    @Test
    void cancelledResultIsNotSuccess() {
        MatchServiceResult result = MatchServiceResult.cancelled();

        assertFalse(result.isError());
        assertFalse(result.isSuccess());
    }

    @Test
    void successWithPositionsCountsEveryPosition() {
        List<MatchInfo> stored = List.of(new MatchInfo(0, 1, "a"));
        MatchPositions all = MatchPositions.of(List.of(new MatchInfo(0, 1, "a"), new MatchInfo(2, 3, "a")));

        MatchServiceResult result = MatchServiceResult.success(stored, all);

        assertTrue(result.isSuccess());
        assertEquals(2, result.getTotalCount());
        assertTrue(result.isCapped());
        assertSame(all, result.getAllPositions());
    }

    @Test
    void successWithPositionsRejectsMismatchedMatches() {
        MatchPositions all = MatchPositions.of(List.of(new MatchInfo(0, 1, "a")));

        assertThrows(
                IllegalArgumentException.class,
                () -> MatchServiceResult.success(List.of(new MatchInfo(1, 2, "a")), all));
        assertThrows(
                IllegalArgumentException.class,
                () -> MatchServiceResult.success(List.of(new MatchInfo(0, 1, "a"), new MatchInfo(2, 3, "a")), all));
        assertThrows(IllegalArgumentException.class, () -> MatchServiceResult.success(List.of(), null));
        assertThrows(IllegalArgumentException.class, () -> MatchServiceResult.success(null, all));
    }

    @Test
    void resultsWithoutMatchesHaveEmptyPositions() {
        assertEquals(0, MatchServiceResult.empty().getAllPositions().size());
        assertEquals(0, MatchServiceResult.error("bad", 0).getAllPositions().size());
        assertEquals(0, MatchServiceResult.warning("slow").getAllPositions().size());
        assertEquals(0, MatchServiceResult.cancelled().getAllPositions().size());
    }

    @Test
    void successWithoutPositionsHasNone() {
        MatchServiceResult result = MatchServiceResult.success(List.of(), 0);

        assertFalse(result.hasAllPositions());
        assertThrows(IllegalStateException.class, result::getAllPositions);
    }
}
