package com.regez.core.model.matching;

/**
 * Purpose: Defines how a single string is tested against a pattern:
 *          a match anywhere in it, or a match of the whole string.
 *          Exercise grading picks one per exercise.
 */
public enum MatchMode {

    /** Matches when Matcher.find() finds a match anywhere in the string. */
    FIND,

    /** Matches when Matcher.matches() matches the entire string. */
    FULL_MATCH
}
