package com.regez.core.grading;

import java.util.List;

/**
 * Defines operations for grading regular expression exercises.
 *
 * <p>Implementations evaluate a regular expression against a collection
 * of test cases and return the grading results.
 */
public interface Grader {

    /**
     * Grades a regular expression against the provided test cases.
     *
     * @param regex the regular expression submitted for grading
     * @param flags the Java Pattern flags to apply
     * @param testCases the test cases containing input text and expected match results
     * @return a GradeResult containing the total number of tests and the
     *         number of tests passed
     */
    GradeResult grade(String regex, int flags, List<GradeTestCase> testCases);
}
