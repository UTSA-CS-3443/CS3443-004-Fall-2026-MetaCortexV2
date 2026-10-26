/* *************************************************
 *  Purpose: Defines operations for loading tutorial
 *           lessons and regex reference content.
 ************************************************* */
package com.regez.core.content;

import java.util.List;

/**
 * Loads tutorial lessons and reference content.
 *
 * <p>Implementations may load from application resources,
 * external files, or in-memory data.
 */
public interface ContentLoader {

    /**
     * Loads the lessons available in the tutorial.
     *
     * @return a list of lessons in display order
     */
    List<Lesson> loadLessons();

    /**
     * Loads the reference token categories.
     *
     * @return a list of reference categories in display order
     */
    List<ReferenceCategory> loadReferenceCategories();
}
