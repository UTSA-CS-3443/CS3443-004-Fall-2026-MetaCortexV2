/* *************************************************
 *  Purpose: Tests LessonText, which words a lesson's
 *           position, solved count, and status for
 *           the Tutorial screen (TUT-2, TUT-3).
 ************************************************* */

package com.regez.regezapp.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.model.grading.LessonStatus;
import org.junit.jupiter.api.Test;

class LessonTextTest {

    private static final int LESSON_COUNT = 9;

    @Test
    void positionUsesOneBasedNumber() {
        assertEquals("Lesson 2 of 9", LessonText.position(1, LESSON_COUNT));
    }

    @Test
    void positionCoversFirstAndLastLesson() {
        assertEquals("Lesson 1 of 9", LessonText.position(0, LESSON_COUNT));
        assertEquals("Lesson 9 of 9", LessonText.position(8, LESSON_COUNT));
    }

    @Test
    void positionOutsideTheCourseIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> LessonText.position(-1, LESSON_COUNT));
        assertThrows(IllegalArgumentException.class, () -> LessonText.position(LESSON_COUNT, LESSON_COUNT));
    }

    @Test
    void solvedSummaryCountsExercises() {
        assertEquals("1 of 3 exercises solved", LessonText.solvedSummary(1, 3));
        assertEquals("0 of 3 exercises solved", LessonText.solvedSummary(0, 3));
        assertEquals("3 of 3 exercises solved", LessonText.solvedSummary(3, 3));
    }

    @Test
    void solvedSummaryIsSingularForOneExercise() {
        assertEquals("1 of 1 exercise solved", LessonText.solvedSummary(1, 1));
    }

    @Test
    void solvedSummaryOutsideRangeIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> LessonText.solvedSummary(-1, 3));
        assertThrows(IllegalArgumentException.class, () -> LessonText.solvedSummary(4, 3));
    }

    @Test
    void statusLabelsMatchTheSpec() {
        assertEquals("Done", LessonText.statusLabel(LessonStatus.DONE));
        assertEquals("In progress", LessonText.statusLabel(LessonStatus.IN_PROGRESS));
        assertEquals("", LessonText.statusLabel(LessonStatus.NOT_STARTED));
    }

    @Test
    void longestStatusLabelIsAtLeastAsLongAsEveryLabel() {
        for (LessonStatus status : LessonStatus.values()) {
            String label = LessonText.statusLabel(status);
            assertTrue(
                    label.length() <= LessonText.LONGEST_STATUS_LABEL.length(),
                    label + " is longer than the reserved status width");
        }
    }

    @Test
    void longestStatusLabelIsTheInProgressLabel() {
        assertEquals("In progress", LessonText.LONGEST_STATUS_LABEL);
    }

    @Test
    void nameUsesOneBasedNumberAndTitle() {
        assertEquals("Lesson 2, Character Classes", LessonText.name(1, "Character Classes"));
    }

    @Test
    void nameWithStatusAddsTheLabel() {
        assertEquals(
                "Lesson 2, Anchors, In progress",
                LessonText.nameWithStatus("Lesson 2, Anchors", LessonStatus.IN_PROGRESS));
        assertEquals("Lesson 2, Anchors, Done", LessonText.nameWithStatus("Lesson 2, Anchors", LessonStatus.DONE));
    }

    @Test
    void nameWithStatusLeavesNotStartedLessonUnchanged() {
        assertEquals("Lesson 2, Anchors", LessonText.nameWithStatus("Lesson 2, Anchors", LessonStatus.NOT_STARTED));
    }

    @Test
    void nullNameArgumentsAreRejected() {
        assertThrows(NullPointerException.class, () -> LessonText.name(0, null));
        assertThrows(NullPointerException.class, () -> LessonText.nameWithStatus(null, LessonStatus.DONE));
    }

    @Test
    void nullStatusIsRejected() {
        assertThrows(NullPointerException.class, () -> LessonText.statusLabel(null));
    }
}
