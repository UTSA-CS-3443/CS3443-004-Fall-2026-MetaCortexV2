package com.regez.core.matching;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Purpose: Tests for the StubMatchService to verify it
 *          returns basic results against the updated interface.
 */
class StubMatchServiceTest {

    @Test
    void compilesPatternWithFlags() {
        MatchService service = new StubMatchService();

        Pattern pattern = service.compilePattern("hello", Pattern.CASE_INSENSITIVE);

        assertTrue(pattern.matcher("HELLO").find());
    }

    @Test
    void findsMultipleMatches() {
        MatchService service = new StubMatchService();

        MatchServiceResult result = service.findMatches("\\d+", "Room 123 and Room 456", 0);

        assertFalse(result.isError());
        assertEquals(2, result.getTotalCount());
        assertEquals(2, result.getMatches().size());
        assertEquals("123", result.getMatches().get(0).getText());
        assertEquals("456", result.getMatches().get(1).getText());
    }

    @Test
    void noMatchesReturnsEmptyResult() {
        MatchService service = new StubMatchService();

        MatchServiceResult result = service.findMatches("\\d+", "Hello world", 0);

        assertFalse(result.isError());
        assertEquals(0, result.getTotalCount());
        assertTrue(result.getMatches().isEmpty());
    }

    @Test
    void invalidRegexReturnsError() {
        MatchService service = new StubMatchService();

        MatchServiceResult result = service.findMatches("[", "Hello world", 0);

        assertTrue(result.isError());
    }
}
