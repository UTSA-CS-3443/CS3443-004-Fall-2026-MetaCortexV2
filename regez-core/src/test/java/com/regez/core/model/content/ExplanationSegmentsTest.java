/* *************************************************
 *  Purpose: Tests ExplanationSegments, which splits
 *           lesson explanations at backticks so
 *           regex tokens show in monospace (TUT-3).
 ************************************************* */

package com.regez.core.model.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.regez.core.model.content.ExplanationSegments.Segment;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExplanationSegmentsTest {

    @Test
    void textWithoutBackticksIsOnePlainRun() {
        assertEquals(List.of(plain("Plain words.")), ExplanationSegments.split("Plain words."));
    }

    @Test
    void backtickedTextBecomesTokenRun() {
        assertEquals(
                List.of(token("[abc]"), plain(" matches a, "), token("\\d"), plain(" digits.")),
                ExplanationSegments.split("`[abc]` matches a, `\\d` digits."));
    }

    @Test
    void unclosedBacktickStaysPlainText() {
        assertEquals(List.of(plain("Use "), token("a"), plain(" or `b")), ExplanationSegments.split("Use `a` or `b"));
    }

    @Test
    void emptyBackticksAddNoRun() {
        assertEquals(List.of(plain("a"), plain("b")), ExplanationSegments.split("a``b"));
    }

    @Test
    void emptyExplanationHasNoRuns() {
        assertEquals(List.of(), ExplanationSegments.split(""));
    }

    @Test
    void segmentWithoutTextIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Segment("", true));
        assertThrows(NullPointerException.class, () -> new Segment(null, false));
    }

    @Test
    void nullExplanationIsRejected() {
        assertThrows(NullPointerException.class, () -> ExplanationSegments.split(null));
    }

    private static Segment plain(String text) {
        return new Segment(text, false);
    }

    private static Segment token(String text) {
        return new Segment(text, true);
    }
}
