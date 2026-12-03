/* *************************************************
 *  Purpose: Tests LessonNavigator, which tracks the
 *           selected lesson and when "Previous" and
 *           "Next" can move (TUT-13).
 ************************************************* */

package com.regez.core.model.tutorial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LessonNavigatorTest {

    private static final int LESSON_COUNT = 9;
    private static final int LAST_INDEX = LESSON_COUNT - 1;

    private final LessonNavigator navigator = new LessonNavigator(LESSON_COUNT);

    @Test
    void startsOnFirstLessonWithOnlyNextAvailable() {
        assertEquals(0, navigator.selectedIndex());
        assertFalse(navigator.canGoPrevious());
        assertTrue(navigator.canGoNext());
    }

    @Test
    void lastLessonHasOnlyPreviousAvailable() {
        navigator.select(LAST_INDEX);

        assertTrue(navigator.canGoPrevious());
        assertFalse(navigator.canGoNext());
    }

    @Test
    void middleLessonHasBothAvailable() {
        navigator.select(4);

        assertTrue(navigator.canGoPrevious());
        assertTrue(navigator.canGoNext());
    }

    @Test
    void nextAndPreviousMoveByOne() {
        navigator.next();
        navigator.next();
        navigator.previous();

        assertEquals(1, navigator.selectedIndex());
    }

    @Test
    void previousOnFirstLessonStaysPut() {
        navigator.previous();

        assertEquals(0, navigator.selectedIndex());
    }

    @Test
    void nextOnLastLessonStaysPut() {
        navigator.select(LAST_INDEX);

        navigator.next();

        assertEquals(LAST_INDEX, navigator.selectedIndex());
    }

    @Test
    void singleLessonCourseHasNeitherAvailable() {
        LessonNavigator single = new LessonNavigator(1);

        assertFalse(single.canGoPrevious());
        assertFalse(single.canGoNext());
    }

    @Test
    void selectOutsideTheCourseIsRejectedAndKeepsSelection() {
        navigator.select(3);

        assertThrows(IllegalArgumentException.class, () -> navigator.select(-1));
        assertThrows(IllegalArgumentException.class, () -> navigator.select(LESSON_COUNT));
        assertEquals(3, navigator.selectedIndex());
    }

    @Test
    void emptyCourseIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new LessonNavigator(0));
    }
}
