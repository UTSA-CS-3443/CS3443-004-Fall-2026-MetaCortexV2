package com.regez.core.model.io;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Purpose: Tests for LineIndex covering each line break style,
 *          offsets on breaks and at the end of the text, and
 *          bad arguments.
 */
class LineIndexTest {

    @Test
    void emptyTextHasOneLine() {
        LineIndex index = LineIndex.of("");
        assertEquals(1, index.lineCount());
        assertArrayEquals(new int[] {0}, index.lineStarts());
        assertEquals(1, index.lineOf(0));
    }

    @Test
    void newlineBreaksLines() {
        LineIndex index = LineIndex.of("ab\ncd\nef");
        assertArrayEquals(new int[] {0, 3, 6}, index.lineStarts());
        assertEquals(1, index.lineOf(0));
        assertEquals(2, index.lineOf(3));
        assertEquals(3, index.lineOf(7));
    }

    @Test
    void carriageReturnNewlineCountsAsOneBreak() {
        LineIndex index = LineIndex.of("ab\r\ncd");
        assertArrayEquals(new int[] {0, 4}, index.lineStarts());
        assertEquals(1, index.lineOf(3));
        assertEquals(2, index.lineOf(4));
    }

    @Test
    void loneCarriageReturnBreaksLines() {
        LineIndex index = LineIndex.of("ab\rcd\ref");
        assertArrayEquals(new int[] {0, 3, 6}, index.lineStarts());
        assertEquals(3, index.lineOf(6));
    }

    @Test
    void mixedBreaksEachCountOnce() {
        LineIndex index = LineIndex.of("a\r\nb\nc\rd");
        assertEquals(4, index.lineCount());
        assertEquals(4, index.lineOf(7));
    }

    @Test
    void offsetOnBreakBelongsToTheLineItEnds() {
        assertEquals(1, LineIndex.of("ab\ncd").lineOf(2));
    }

    @Test
    void endOfTextWithoutFinalBreakIsLastLine() {
        assertEquals(2, LineIndex.of("ab\ncd").lineOf(5));
    }

    @Test
    void endOfTextAfterFinalBreakIsTheEmptyLineAfterIt() {
        LineIndex index = LineIndex.of("ab\n");
        assertEquals(1, index.lineCount());
        assertEquals(1, index.lineOf(2));
        assertEquals(2, index.lineOf(3));
    }

    @Test
    void endOfTextAfterFinalCarriageReturnNewline() {
        assertEquals(2, LineIndex.of("ab\r\n").lineOf(4));
    }

    @Test
    void endOfTextAfterFinalLoneCarriageReturn() {
        assertEquals(2, LineIndex.of("ab\r").lineOf(3));
    }

    @Test
    void manyLinesGrowTheIndex() {
        LineIndex index = LineIndex.of("x\n".repeat(100) + "end");
        assertEquals(101, index.lineCount());
        assertEquals(101, index.lineOf(200));
    }

    @Test
    void lineStartsReturnsACopy() {
        LineIndex index = LineIndex.of("a\nb");
        index.lineStarts()[1] = 99;
        assertArrayEquals(new int[] {0, 2}, index.lineStarts());
    }

    @Test
    void nullTextIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> LineIndex.of(null));
    }

    @Test
    void negativeOffsetIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> LineIndex.of("a").lineOf(-1));
    }
}
