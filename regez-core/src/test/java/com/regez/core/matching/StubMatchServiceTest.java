package com.regez.core.matching;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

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

        var matches = service.findMatches("\\d+", "Room 123 and Room 456", 0);

        assertEquals(2, matches.size());
        assertEquals("123", matches.get(0).group());
        assertEquals("456", matches.get(1).group());
    }
}
