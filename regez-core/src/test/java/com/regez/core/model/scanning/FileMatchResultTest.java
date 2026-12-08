package com.regez.core.model.scanning;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.regez.core.model.matching.MatchInfo;
import com.regez.core.model.matching.MatchServiceResult;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Purpose: Tests for FileMatchResult's match line numbers.
 */
class FileMatchResultTest {

    private static final Path PATH = Path.of("a.txt");

    private static MatchServiceResult twoMatches() {
        return MatchServiceResult.success(List.of(new MatchInfo(0, 1, "a"), new MatchInfo(4, 5, "a")), 2);
    }

    @Test
    void returnsRecordedLines() {
        FileMatchResult result = new FileMatchResult(PATH, twoMatches(), new int[] {1, 2});
        assertEquals(1, result.getMatchLine(0));
        assertEquals(2, result.getMatchLine(1));
    }

    @Test
    void returnsMinusOneWhenLinesNotRecorded() {
        assertEquals(-1, new FileMatchResult(PATH, twoMatches()).getMatchLine(0));
    }

    @Test
    void copiesTheLinesArray() {
        int[] lines = {1, 2};
        FileMatchResult result = new FileMatchResult(PATH, twoMatches(), lines);
        lines[0] = 99;
        assertEquals(1, result.getMatchLine(0));
    }

    @Test
    void rejectsLinesThatDoNotMatchTheStoredMatches() {
        assertThrows(IllegalArgumentException.class, () -> new FileMatchResult(PATH, twoMatches(), new int[] {1}));
    }

    @Test
    void rejectsNullLines() {
        assertThrows(IllegalArgumentException.class, () -> new FileMatchResult(PATH, twoMatches(), (int[]) null));
    }

    @Test
    void rejectsNullMatchResultWithLines() {
        assertThrows(IllegalArgumentException.class, () -> new FileMatchResult(PATH, null, new int[0]));
    }
}
