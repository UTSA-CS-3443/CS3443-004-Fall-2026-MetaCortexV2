/* *************************************************
 *  Purpose: Tests converting between file offsets
 *           and file view offsets around \r\n line
 *           breaks.
 ************************************************* */

package com.regez.regezapp.workspace.folder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ViewOffsetMapTest {

    @Test
    void textWithoutCrlfKeepsOffsets() {
        ViewOffsetMap map = ViewOffsetMap.of("a\nb\rc");
        assertEquals(0, map.toView(0));
        assertEquals(4, map.toView(4));
        assertEquals(5, map.toView(5));
    }

    @Test
    void eachCrlfBeforeAnOffsetShiftsItBackOne() {
        // "Apache" on line 2 and line 3, as in a CRLF license file.
        String text = "x\r\nApache\r\nApache";
        ViewOffsetMap map = ViewOffsetMap.of(text);
        String view = text.replace("\r\n", "\n");

        int first = text.indexOf("Apache");
        int second = text.lastIndexOf("Apache");
        assertEquals("Apache", view.substring(map.toView(first), map.toView(first + 6)));
        assertEquals("Apache", view.substring(map.toView(second), map.toView(second + 6)));
    }

    @Test
    void offsetOnABreakStaysOnIt() {
        ViewOffsetMap map = ViewOffsetMap.of("ab\r\ncd");
        assertEquals(2, map.toView(2)); // the \r
        assertEquals(2, map.toView(3)); // between \r and \n
        assertEquals(3, map.toView(4)); // start of "cd"
    }

    @Test
    void endOfTextAfterFinalCrlf() {
        assertEquals(3, ViewOffsetMap.of("ab\r\n").toView(4));
    }

    @Test
    void manyBreaksGrowTheMap() {
        String text = "x\r\n".repeat(100) + "end";
        assertEquals(200, ViewOffsetMap.of(text).toView(300));
    }

    @Test
    void mixedBreaksOnlyCountCrlf() {
        String text = "a\rb\nc\r\nd";
        assertEquals(6, ViewOffsetMap.of(text).toView(7));
    }

    @Test
    void noneKeepsOffsets() {
        assertEquals(9, ViewOffsetMap.none().toView(9));
    }

    @Test
    void nullTextIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> ViewOffsetMap.of(null));
    }

    @Test
    void toSourceWithoutCrlfKeepsOffsets() {
        assertEquals(2, ViewOffsetMap.of("a\nb").toSource(2));
        assertEquals(3, ViewOffsetMap.none().toSource(3));
    }

    @Test
    void toSourceUndoesToViewOffBreaks() {
        String text = "x\r\nApache\r\n\r\nend";
        ViewOffsetMap map = ViewOffsetMap.of(text);
        for (int i = 0; i <= text.length(); i++) {
            boolean insideBreak = i > 0 && text.startsWith("\r\n", i - 1);
            if (!insideBreak) {
                assertEquals(i, map.toSource(map.toView(i)), "offset " + i);
            }
        }
    }

    @Test
    void viewLineBreakMapsToItsCarriageReturn() {
        ViewOffsetMap map = ViewOffsetMap.of("ab\r\ncd");
        assertEquals(2, map.toSource(2)); // the view's \n stands for the \r\n
        assertEquals(4, map.toSource(3)); // start of "cd"
    }

    @Test
    void toSourceAtEndOfTextAfterFinalCrlf() {
        assertEquals(4, ViewOffsetMap.of("ab\r\n").toSource(3));
    }
}
