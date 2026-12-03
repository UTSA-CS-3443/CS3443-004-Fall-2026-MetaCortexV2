package com.regez.core.model.grading;

/**
 * Purpose: Says how a grading run ended, so a caller can tell a
 *          finished grade from one with nothing to grade or one
 *          that was cut short. The per-case outcomes alone cannot,
 *          because all of the unfinished kinds leave cases NEUTRAL.
 */
public enum GradeStatus {

    /** Every test case was run against the pattern. */
    COMPLETED,

    /** There was no pattern to grade, so no case was run. */
    EMPTY_PATTERN,

    /** The pattern did not compile, so no case was run. */
    INVALID_PATTERN,

    /** Grading ran out of time; the cases from that point on were not graded. */
    TIMED_OUT,

    /** The regex engine overflowed its stack; the cases from that point on were not graded. */
    TOO_COMPLEX,

    /** The caller cancelled grading; the cases from that point on were not graded. */
    CANCELLED
}
