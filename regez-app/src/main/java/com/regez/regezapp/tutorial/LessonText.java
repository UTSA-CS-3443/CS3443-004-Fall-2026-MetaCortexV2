/* *************************************************
 *  Purpose: Builds the words the Tutorial screen
 *           shows for a lesson's position, solved
 *           count, and status (TUT-2, TUT-3).
 ************************************************* */

package com.regez.regezapp.tutorial;

import com.regez.core.grading.LessonStatus;
import java.util.Objects;

/**
 * Text for the lesson sidebar and header. Core derives the numbers and
 * statuses; this class only words them.
 */
final class LessonText {

    /** The longest status label, used to reserve the sidebar's status column. */
    static final String LONGEST_STATUS_LABEL = "In progress";

    private static final String DONE_LABEL = "Done";
    private static final String NOT_STARTED_LABEL = "";

    private LessonText() {}

    /**
     * Describes where a lesson sits in the course.
     *
     * @param index the lesson's 0-based index
     * @param lessonCount the number of lessons
     * @return text such as "Lesson 2 of 9"
     * @throws IllegalArgumentException if index is outside 0 to lessonCount - 1
     */
    static String position(int index, int lessonCount) {
        if (index < 0 || index >= lessonCount) {
            throw new IllegalArgumentException("Lesson index " + index + " is outside 0 to " + (lessonCount - 1));
        }
        return "Lesson " + number(index) + " of " + lessonCount;
    }

    /**
     * Describes how many of a lesson's exercises are solved.
     *
     * @param solvedCount the number of solved exercises
     * @param exerciseCount the number of exercises in the lesson
     * @return text such as "1 of 3 exercises solved", or "1 of 1 exercise
     *     solved" for a single-exercise lesson
     * @throws IllegalArgumentException if solvedCount is negative or above exerciseCount
     */
    static String solvedSummary(int solvedCount, int exerciseCount) {
        if (solvedCount < 0 || solvedCount > exerciseCount) {
            throw new IllegalArgumentException("Solved count " + solvedCount + " is outside 0 to " + exerciseCount);
        }
        String noun = exerciseCount == 1 ? "exercise" : "exercises";
        return solvedCount + " of " + exerciseCount + " " + noun + " solved";
    }

    /**
     * Names a lesson's status for the sidebar.
     *
     * @param status the lesson status
     * @return "Done", "In progress", or empty text for a lesson not started
     * @throws NullPointerException if status is null
     */
    static String statusLabel(LessonStatus status) {
        return switch (Objects.requireNonNull(status, "status")) {
            case DONE -> DONE_LABEL;
            case IN_PROGRESS -> LONGEST_STATUS_LABEL;
            case NOT_STARTED -> NOT_STARTED_LABEL;
        };
    }

    /**
     * Converts a 0-based lesson index to the number the learner sees.
     *
     * @param index the 0-based index
     * @return the 1-based lesson number
     */
    static int number(int index) {
        return index + 1;
    }
}
