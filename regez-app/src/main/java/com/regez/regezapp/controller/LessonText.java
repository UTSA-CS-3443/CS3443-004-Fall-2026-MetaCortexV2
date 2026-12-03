/* *************************************************
 *  Purpose: Builds the words the Tutorial screen
 *           shows for a lesson's position, name,
 *           solved count, and status (TUT-2, TUT-3).
 ************************************************* */

package com.regez.regezapp.controller;

import com.regez.core.model.grading.LessonStatus;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Objects;

/**
 * Text for the lesson sidebar and header. Core derives the numbers and
 * statuses; this class only words them.
 */
public final class LessonText {

    private static final String LESSON_PREFIX = "Lesson ";
    private static final String OF = " of ";
    private static final String NAME_SEPARATOR = ", ";
    private static final String EXERCISE_SINGULAR = "exercise";
    private static final String EXERCISE_PLURAL = "exercises";
    private static final String SOLVED_SUFFIX = " solved";
    private static final String DONE_LABEL = "Done";
    private static final String IN_PROGRESS_LABEL = "In progress";
    private static final String NOT_STARTED_LABEL = "";

    /**
     * The longest status label, which the sidebar uses to reserve its
     * status column. Derived from every status, so a longer label added
     * later is reserved for automatically.
     */
    public static final String LONGEST_STATUS_LABEL = Arrays.stream(LessonStatus.values())
            .map(LessonText::statusLabel)
            .max(Comparator.comparingInt(String::length))
            .orElseThrow();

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
        return LESSON_PREFIX + number(index) + OF + lessonCount;
    }

    /**
     * Names a lesson for screen readers.
     *
     * @param index the lesson's 0-based index
     * @param title the lesson title
     * @return text such as "Lesson 2, Character Classes"
     * @throws NullPointerException if title is null
     */
    public static String name(int index, String title) {
        return LESSON_PREFIX + number(index) + NAME_SEPARATOR + Objects.requireNonNull(title, "title");
    }

    /**
     * Adds a lesson's status to its name, for screen readers.
     *
     * @param name the lesson name from {@link #name}
     * @param status the lesson status
     * @return the name alone for a lesson not started, else text such as
     *     "Lesson 2, Character Classes, In progress"
     * @throws NullPointerException if name or status is null
     */
    public static String nameWithStatus(String name, LessonStatus status) {
        String label = statusLabel(status);
        Objects.requireNonNull(name, "name");
        return label.isEmpty() ? name : name + NAME_SEPARATOR + label;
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
        String noun = exerciseCount == 1 ? EXERCISE_SINGULAR : EXERCISE_PLURAL;
        return solvedCount + OF + exerciseCount + " " + noun + SOLVED_SUFFIX;
    }

    /**
     * Names a lesson's status for the sidebar.
     *
     * @param status the lesson status
     * @return "Done", "In progress", or empty text for a lesson not started
     * @throws NullPointerException if status is null
     */
    public static String statusLabel(LessonStatus status) {
        return switch (Objects.requireNonNull(status, "status")) {
            case DONE -> DONE_LABEL;
            case IN_PROGRESS -> IN_PROGRESS_LABEL;
            case NOT_STARTED -> NOT_STARTED_LABEL;
        };
    }

    /**
     * Converts a 0-based lesson index to the number the learner sees.
     *
     * @param index the 0-based index
     * @return the 1-based lesson number
     */
    public static int number(int index) {
        return index + 1;
    }
}
