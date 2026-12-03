/* *************************************************
 *  Purpose: Represents a tutorial lesson with its
 *           explanation and exercises.
 ************************************************* */
package com.regez.core.model.content;

import java.util.List;

/**
 * A tutorial lesson containing exercises.
 *
 * @param id the lesson id (e.g. "lesson-01")
 * @param title the display title
 * @param explanation the introductory explanation text
 * @param exercises the exercises in this lesson
 */
public record Lesson(String id, String title, String explanation, List<Exercise> exercises) {

    /**
     * Validates the lesson and copies its exercise list.
     *
     * @throws IllegalArgumentException if id, title, or explanation is null
     *     or blank, or exercises is null or empty
     */
    public Lesson {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Lesson id must not be null or blank");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Lesson title must not be null or blank");
        }
        if (explanation == null || explanation.isBlank()) {
            throw new IllegalArgumentException("Lesson explanation must not be null or blank");
        }
        if (exercises == null || exercises.isEmpty()) {
            throw new IllegalArgumentException("Exercises must not be null or empty");
        }
        exercises = List.copyOf(exercises);
    }
}
