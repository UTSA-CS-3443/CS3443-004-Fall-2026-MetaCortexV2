/* *************************************************
 *  Purpose: Represents a single tutorial exercise
 *           with test strings, hints, and solution.
 ************************************************* */
package com.regez.core.model.content;

import com.regez.core.model.grading.GradeTestCase;
import com.regez.core.model.matching.MatchMode;
import java.util.ArrayList;
import java.util.List;

/**
 * A tutorial exercise with grading criteria and help content.
 *
 * @param id the exercise id in "N.M" format
 * @param title the display title
 * @param prompt the instruction text
 * @param matchMode find or full-match grading mode
 * @param shouldMatch test strings the solution must match
 * @param shouldNotMatch test strings the solution must not match
 * @param hint optional hint text, or null
 * @param solution the solution regex pattern
 * @param solutionNote optional explanation of the solution, or null
 */
public record Exercise(
        String id,
        String title,
        String prompt,
        MatchMode matchMode,
        List<TestString> shouldMatch,
        List<TestString> shouldNotMatch,
        String hint,
        String solution,
        String solutionNote) {

    /**
     * Validates the exercise and copies its test-string lists.
     *
     * @throws IllegalArgumentException if id, title, prompt, or solution is
     *     null or blank, matchMode is null, either test-string list is null or
     *     empty, or hint or solutionNote is present but blank
     */
    public Exercise {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Exercise id must not be null or blank");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Exercise title must not be null or blank");
        }
        if (prompt == null || prompt.isBlank()) {
            throw new IllegalArgumentException("Exercise prompt must not be null or blank");
        }
        if (matchMode == null) {
            throw new IllegalArgumentException("Match mode must not be null");
        }
        if (shouldMatch == null || shouldMatch.isEmpty()) {
            throw new IllegalArgumentException("Should-match list must not be null or empty");
        }
        if (shouldNotMatch == null || shouldNotMatch.isEmpty()) {
            throw new IllegalArgumentException("Should-not-match list must not be null or empty");
        }
        if (solution == null || solution.isBlank()) {
            throw new IllegalArgumentException("Solution must not be null or blank");
        }
        requireAbsentOrNonBlank(hint, "Hint");
        requireAbsentOrNonBlank(solutionNote, "Solution note");
        shouldMatch = List.copyOf(shouldMatch);
        shouldNotMatch = List.copyOf(shouldNotMatch);
    }

    /**
     * Checks that an optional text field is either absent or has visible text,
     * so a blank value cannot show an empty help panel.
     *
     * @param value the field value, or null when absent
     * @param fieldName the field's display name, used in the error message
     * @throws IllegalArgumentException if the value is present but blank
     */
    private static void requireAbsentOrNonBlank(String value, String fieldName) {
        if (value != null && value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must be null or non-blank");
        }
    }

    /**
     * Converts this exercise's test strings into grader input, so
     * every caller grades an exercise from the same case list.
     * Should-match cases come first, then should-not-match cases,
     * each keeping its custom failure message.
     *
     * @return an unmodifiable list of grade test cases
     */
    public List<GradeTestCase> toGradeTestCases() {
        List<GradeTestCase> testCases = new ArrayList<>(shouldMatch.size() + shouldNotMatch.size());
        addTestCases(testCases, shouldMatch, true);
        addTestCases(testCases, shouldNotMatch, false);
        return List.copyOf(testCases);
    }

    /**
     * Appends one grade test case per test string.
     *
     * @param target the list to append to
     * @param testStrings the test strings to convert
     * @param expectedMatch true if the solution should match these strings
     */
    private static void addTestCases(List<GradeTestCase> target, List<TestString> testStrings, boolean expectedMatch) {
        for (TestString testString : testStrings) {
            target.add(new GradeTestCase(testString.string(), expectedMatch, testString.failureMessage()));
        }
    }
}
