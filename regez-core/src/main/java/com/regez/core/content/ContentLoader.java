package com.regez.core.content;

import java.util.List;

/**
 * Defines operations for loading tutorial lessons and regex reference content.
 *
 * <p>Implementations may load content from application resources,
 * external files, or temporary in-memory data.
 */
public interface ContentLoader {

    /**
     * Loads the lessons available in the tutorial.
     *
     * @return a list of available lessons, or an empty list if none exist
     */
    List<Lesson> loadLessons();

    /**
     * Loads the regular expression tokens used by the reference screen.
     *
     * @return a list of reference tokens, or an empty list if none exist
     */
    List<ReferenceToken> loadReferenceTokens();
}
