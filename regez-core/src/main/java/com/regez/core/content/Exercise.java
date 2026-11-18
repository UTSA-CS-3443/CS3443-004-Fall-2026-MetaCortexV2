/* *************************************************
 *  Purpose: Represents a single tutorial exercise
 *           with test strings, hints, and solution.
 ************************************************* */
package com.regez.core.content;

import com.regez.core.matching.MatchMode;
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
        shouldMatch = List.copyOf(shouldMatch);
        shouldNotMatch = List.copyOf(shouldNotMatch);
    }
}
