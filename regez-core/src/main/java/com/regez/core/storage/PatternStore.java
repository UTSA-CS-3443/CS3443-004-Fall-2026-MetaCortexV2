package com.regez.core.storage;

import java.util.List;

/**
 * Defines operations for storing and managing named regular expression patterns.
 *
 * <p>Implementations may store patterns in memory or persist them to a file
 * or database.
 */
public interface PatternStore {

    /**
     * Saves a regular expression under the specified name.
     *
     * @param name the name used to identify the pattern
     * @param regex the regular expression to store
     */
    void savePattern(String name, String regex);

    /**
     * Retrieves the regular expression associated with a name.
     *
     * @param name the name of the saved pattern
     * @return the saved regular expression, or null if no pattern exists
     */
    String getPattern(String name);

    /**
     * Returns the names of all saved patterns.
     *
     * @return a list containing the saved pattern names
     */
    List<String> getSavedPatternNames();

    /**
     * Deletes the pattern associated with the specified name.
     *
     * @param name the name of the pattern to delete
     */
    void deletePattern(String name);
}
