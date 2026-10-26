package com.regez.core.grading;

/**
 * Purpose: Defines how a test string is matched against a pattern
 *          during exercise grading.
 */
public enum MatchMode {

    /** Passes when Matcher.find() finds a match anywhere in the string. */
    FIND,

    /** Passes when Matcher.matches() matches the entire string. */
    FULL_MATCH
}
