/* *************************************************
 *  Purpose: Splits a lesson explanation into plain
 *           text and regex tokens, so tokens can be
 *           shown in monospace (TUT-3).
 ************************************************* */

package com.regez.core.model.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Lesson explanations mark regex tokens with backticks, as in
 * "`[abc]` matches a, b, or c". This splits the text at the backticks.
 */
public final class ExplanationSegments {

    private static final char TOKEN_DELIMITER = '`';

    private ExplanationSegments() {}

    /**
     * One run of explanation text.
     *
     * @param text the text, without backticks
     * @param isToken true if the text was between backticks
     */
    public record Segment(String text, boolean isToken) {

        /**
         * Validates the run.
         *
         * @throws NullPointerException if text is null
         * @throws IllegalArgumentException if text is empty
         */
        public Segment {
            Objects.requireNonNull(text, "text");
            if (text.isEmpty()) {
                throw new IllegalArgumentException("A segment must have text");
            }
        }
    }

    /**
     * Splits an explanation into plain and token runs, in order. Empty
     * runs are dropped, so two plain runs can be adjacent. A token cannot
     * contain a backtick. A backtick with no closing partner is kept as
     * plain text, so a typo in content never hides the rest of the text.
     *
     * @param explanation the explanation text
     * @return the runs in order
     * @throws NullPointerException if explanation is null
     */
    public static List<Segment> split(String explanation) {
        Objects.requireNonNull(explanation, "explanation");
        List<Segment> segments = new ArrayList<>();
        int start = 0;
        int open = explanation.indexOf(TOKEN_DELIMITER);
        while (open >= 0) {
            int close = explanation.indexOf(TOKEN_DELIMITER, open + 1);
            if (close < 0) {
                break;
            }
            addIfNotEmpty(segments, explanation.substring(start, open), false);
            addIfNotEmpty(segments, explanation.substring(open + 1, close), true);
            start = close + 1;
            open = explanation.indexOf(TOKEN_DELIMITER, start);
        }
        addIfNotEmpty(segments, explanation.substring(start), false);
        return List.copyOf(segments);
    }

    /**
     * Appends a run unless its text is empty.
     *
     * @param segments the list to append to
     * @param text the run's text
     * @param isToken true if the run is a regex token
     */
    private static void addIfNotEmpty(List<Segment> segments, String text, boolean isToken) {
        if (!text.isEmpty()) {
            segments.add(new Segment(text, isToken));
        }
    }
}
