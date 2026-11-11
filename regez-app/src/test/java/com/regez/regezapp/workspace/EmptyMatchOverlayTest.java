/* *************************************************
 *  Purpose: Tests EmptyMatchOverlay's pure helpers:
 *           shifting markers on edits, the checks
 *           and tab stops behind column arithmetic,
 *           and the binary search.
 ************************************************* */

package com.regez.regezapp.workspace;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EmptyMatchOverlayTest {

    /** Verify inserted text pushes later markers and leaves earlier ones. */
    @Test
    void insertShiftsLaterMarkers() {
        // Insert 3 characters at offset 5.
        int[] shifted = EmptyMatchOverlay.shiftPositions(new int[] {0, 5, 6, 10}, 5, 5, 3);
        assertArrayEquals(new int[] {0, 5, 9, 13}, shifted);
    }

    /** Verify deleted text pulls later markers back and collapses those inside it. */
    @Test
    void deleteCollapsesMarkersInsideRemovedText() {
        // Delete offsets 4 to 8.
        int[] shifted = EmptyMatchOverlay.shiftPositions(new int[] {2, 4, 5, 7, 8, 12}, 4, 8, -4);
        assertArrayEquals(new int[] {2, 4, 8}, shifted);
    }

    /** Verify a replacement shifts by the net change in length. */
    @Test
    void replaceShiftsByNetLength() {
        // Replace offsets 3 to 5 with 6 characters: net +4.
        int[] shifted = EmptyMatchOverlay.shiftPositions(new int[] {1, 4, 5, 9}, 3, 5, 4);
        assertArrayEquals(new int[] {1, 3, 9, 13}, shifted);
    }

    /** Verify an edit with no markers returns no markers. */
    @Test
    void shiftWithNoMarkersIsEmpty() {
        assertArrayEquals(new int[0], EmptyMatchOverlay.shiftPositions(new int[0], 0, 0, 5));
    }

    /** Verify one-column characters and tabs allow column arithmetic and others do not. */
    @Test
    void fixedWidthCheck() {
        assertTrue(EmptyMatchOverlay.isFixedWidth("the quick brown fox ~!@#"));
        assertTrue(EmptyMatchOverlay.isFixedWidth(""));
        assertTrue(EmptyMatchOverlay.isFixedWidth("\tindented\tcode"));
        assertTrue(EmptyMatchOverlay.isFixedWidth("café ñandú Łódź"));
        assertTrue(EmptyMatchOverlay.isFixedWidth("λόγος привет"));
        assertFalse(EmptyMatchOverlay.isFixedWidth("漢字"));
        assertFalse(EmptyMatchOverlay.isFixedWidth("bell\u0007"));
        // A combining accent takes no width of its own.
        assertFalse(EmptyMatchOverlay.isFixedWidth("café"));
        // Cyrillic I with grave is missing from the font.
        assertFalse(EmptyMatchOverlay.isFixedWidth("Ѝ"));
    }

    /** Verify a tab advances to the next tab stop and other characters one column. */
    @Test
    void nextColumnHandlesTabStops() {
        assertEquals(1, EmptyMatchOverlay.nextColumn(0, 'a'));
        assertEquals(8, EmptyMatchOverlay.nextColumn(0, '\t'));
        assertEquals(8, EmptyMatchOverlay.nextColumn(3, '\t'));
        assertEquals(16, EmptyMatchOverlay.nextColumn(8, '\t'));
        assertEquals(16, EmptyMatchOverlay.nextColumn(15, '\t'));
    }

    /** Verify the plain prefix stops at the first wide or control character and at the limit. */
    @Test
    void plainPrefixLengthStopsAtLimitOrUnsafeChar() {
        assertEquals(3, EmptyMatchOverlay.plainPrefixLength("abc\tdef", 40));
        assertEquals(5, EmptyMatchOverlay.plainPrefixLength("abcdefgh", 5));
        assertEquals(0, EmptyMatchOverlay.plainPrefixLength("\tabc", 40));
        assertEquals(2, EmptyMatchOverlay.plainPrefixLength("ab", 40));
    }

    /** Verify a 1 px stroke always lands centered on a pixel, wherever it started. */
    @Test
    void snapStrokeCentersOnePixelLines() {
        // Character width 8.4 px puts markers at every fraction of a pixel.
        for (double x : new double[] {540.0, 540.4, 540.8, 541.2, 541.6}) {
            double snapped = EmptyMatchOverlay.snapStroke(x, 1, 1);
            assertEquals(0.5, snapped - Math.floor(snapped), 1e-9, "x=" + x);
            assertTrue(Math.abs(snapped - x) <= 0.5 + 1e-9, "moved more than half a pixel from " + x);
        }
    }

    /** Verify a 2 px stroke lands on a pixel boundary, and scaling uses device pixels. */
    @Test
    void snapStrokeHandlesEvenWidthsAndScaling() {
        assertEquals(541.0, EmptyMatchOverlay.snapStroke(540.8, 2, 1), 1e-9);
        // At 150% scaling, a 1-unit stroke's left edge falls on a device pixel.
        double snapped = EmptyMatchOverlay.snapStroke(10.3, 1, 1.5);
        double leftEdgeInDevicePixels = (snapped - 0.5) * 1.5;
        assertEquals(Math.rint(leftEdgeInDevicePixels), leftEdgeInDevicePixels, 1e-9);
    }

    /** Verify edges round to the nearest device pixel. */
    @Test
    void snapEdgeRoundsToDevicePixels() {
        assertEquals(12.0, EmptyMatchOverlay.snapEdge(12.3, 1), 1e-9);
        assertEquals(13.0, EmptyMatchOverlay.snapEdge(12.6, 1), 1e-9);
        assertEquals(12.0, EmptyMatchOverlay.snapEdge(12.1, 2), 1e-9);
        assertEquals(12.5, EmptyMatchOverlay.snapEdge(12.4, 2), 1e-9);
    }

    /** Verify the binary search at both ends and between offsets. */
    @Test
    void firstAtOrAfterFindsBoundary() {
        int[] sorted = {2, 5, 5, 9};
        assertEquals(0, EmptyMatchOverlay.firstAtOrAfter(sorted, 0));
        assertEquals(1, EmptyMatchOverlay.firstAtOrAfter(sorted, 5));
        assertEquals(3, EmptyMatchOverlay.firstAtOrAfter(sorted, 6));
        assertEquals(4, EmptyMatchOverlay.firstAtOrAfter(sorted, 10));
        assertEquals(0, EmptyMatchOverlay.firstAtOrAfter(new int[0], 3));
    }
}
