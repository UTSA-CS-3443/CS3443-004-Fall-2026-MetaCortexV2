package com.regez.core.model.storage;

import java.util.List;
import java.util.Optional;

/**
 * Defines operations for storing and managing named, saved patterns.
 *
 * <p>Names are trimmed and compared case-insensitively, so "Email" and
 * "email" are the same entry. A pattern with a syntax error is stored like
 * any other and flagged through {@link SavedPattern#hasWarning()}.
 */
public interface PatternStore {

    /**
     * Returns every saved pattern, in the order they were first saved.
     *
     * @return an unmodifiable list of saved patterns
     */
    List<SavedPattern> getAll();

    /**
     * Finds a saved pattern by name.
     *
     * @param name the name to look up
     * @return the saved pattern, or empty if none has that name
     */
    Optional<SavedPattern> find(String name);

    /**
     * Checks whether a name is already taken, for the overwrite check.
     *
     * @param name the name to check
     * @return true if a saved pattern has that name
     */
    boolean exists(String name);

    /**
     * Saves a new pattern.
     *
     * @param name the name to save it under
     * @param pattern the regular expression text
     * @param flags the Java Pattern flags
     * @return the stored entry
     * @throws DuplicatePatternNameException if the name is already taken
     * @throws IllegalArgumentException if name is null or blank, or pattern is null
     */
    SavedPattern create(String name, String pattern, int flags);

    /**
     * Overwrites an existing pattern, keeping its name and created time.
     *
     * @param name the name of the entry to overwrite
     * @param pattern the new regular expression text
     * @param flags the new Java Pattern flags
     * @return the stored entry
     * @throws IllegalArgumentException if no pattern has that name, or pattern is null
     */
    SavedPattern update(String name, String pattern, int flags);

    /**
     * Deletes a saved pattern.
     *
     * @param name the name of the entry to delete
     * @return true if an entry was removed
     */
    boolean delete(String name);
}
