/* *************************************************
 *  Purpose: Tracks which lesson the Tutorial shows
 *           and whether "Previous" and "Next" can move
 *           (TUT-13).
 ************************************************* */

package com.regez.regezapp.tutorial;

/**
 * The selected lesson index and the rules for moving it. Holds no
 * JavaFX state, so navigation can be tested without a window; the
 * controller copies this state onto the buttons.
 */
final class LessonNavigator {

    private final int lessonCount;
    private int selectedIndex;

    /**
     * Creates a navigator with the first lesson selected.
     *
     * @param lessonCount the number of lessons
     * @throws IllegalArgumentException if lessonCount is less than one
     */
    LessonNavigator(int lessonCount) {
        if (lessonCount < 1) {
            throw new IllegalArgumentException("The tutorial needs at least one lesson, got " + lessonCount);
        }
        this.lessonCount = lessonCount;
    }

    /** @return the selected lesson's 0-based index */
    int selectedIndex() {
        return selectedIndex;
    }

    /** @return the number of lessons */
    int lessonCount() {
        return lessonCount;
    }

    /** @return true unless the first lesson is selected */
    boolean canGoPrevious() {
        return selectedIndex > 0;
    }

    /** @return true unless the last lesson is selected */
    boolean canGoNext() {
        return selectedIndex < lessonCount - 1;
    }

    /**
     * Selects a lesson.
     *
     * @param index the lesson's 0-based index
     * @throws IllegalArgumentException if index is outside 0 to lessonCount - 1
     */
    void select(int index) {
        if (index < 0 || index >= lessonCount) {
            throw new IllegalArgumentException("Lesson index " + index + " is outside 0 to " + (lessonCount - 1));
        }
        selectedIndex = index;
    }

    /** Selects the previous lesson; does nothing on the first lesson. */
    void previous() {
        if (canGoPrevious()) {
            selectedIndex--;
        }
    }

    /** Selects the next lesson; does nothing on the last lesson. */
    void next() {
        if (canGoNext()) {
            selectedIndex++;
        }
    }
}
