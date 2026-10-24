package com.regez.core.matching;

import static org.junit.jupiter.api.Assertions.assertFalse;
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
}
