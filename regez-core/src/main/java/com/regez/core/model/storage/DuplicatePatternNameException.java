package com.regez.core.model.storage;

/**
 * Purpose: Thrown when saving a new pattern under a name that is
 *          already taken, so the caller can offer overwrite instead.
 */
public class DuplicatePatternNameException extends IllegalArgumentException {

    public DuplicatePatternNameException(String name) {
        super("A pattern named \"" + name + "\" already exists");
    }
}
