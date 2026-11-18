/* *************************************************
 *  Purpose: Tests ReferenceFilter, which narrows
 *           the Reference screen's categories to
 *           the tokens matching a search (REF-3).
 ************************************************* */

package com.regez.regezapp.reference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.content.JsonContentLoader;
import com.regez.core.content.ReferenceCategory;
import com.regez.core.content.ReferenceToken;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReferenceFilterTest {

    private static final ReferenceToken CARET = new ReferenceToken("^", "Start of input");
    private static final ReferenceToken DOLLAR = new ReferenceToken("$", "End of input");
    private static final ReferenceToken DIGIT = new ReferenceToken("\\d", "A digit");
    private static final ReferenceToken WORD = new ReferenceToken("\\w", "A word character");
    private static final ReferenceToken STAR = new ReferenceToken("*", "Zero or more");

    private static final ReferenceCategory ANCHORS = new ReferenceCategory("Anchors", List.of(CARET, DOLLAR));
    private static final ReferenceCategory CLASSES = new ReferenceCategory("Character classes", List.of(DIGIT, WORD));
    private static final ReferenceCategory QUANTIFIERS = new ReferenceCategory("Quantifiers", List.of(STAR));
    private static final List<ReferenceCategory> ALL = List.of(ANCHORS, CLASSES, QUANTIFIERS);

    /** An empty query keeps every category and token. */
    @Test
    void emptyQueryReturnsEverything() {
        assertEquals(ALL, ReferenceFilter.filter(ALL, ""));
    }

    /** A query of only spaces is treated as empty. */
    @Test
    void blankQueryReturnsEverything() {
        assertEquals(ALL, ReferenceFilter.filter(ALL, "   "));
    }

    /** A query matching only a meaning keeps that token and hides other categories. */
    @Test
    void meaningMatchKeepsOnlyMatchingTokens() {
        List<ReferenceCategory> result = ReferenceFilter.filter(ALL, "digit");

        assertEquals(List.of(new ReferenceCategory("Character classes", List.of(DIGIT))), result);
    }

    /** Matching ignores case in both the query and the content. */
    @Test
    void matchingIsCaseInsensitive() {
        List<ReferenceCategory> result = ReferenceFilter.filter(ALL, "WORD CHAR");

        assertEquals(List.of(new ReferenceCategory("Character classes", List.of(WORD))), result);
    }

    /** A query matching token text, not its meaning, keeps that token. */
    @Test
    void tokenTextMatchKeepsToken() {
        List<ReferenceCategory> result = ReferenceFilter.filter(ALL, "\\d");

        assertEquals(List.of(new ReferenceCategory("Character classes", List.of(DIGIT))), result);
    }

    /** A query matching a category name keeps the whole category and hides the rest. */
    @Test
    void categoryNameMatchKeepsWholeCategory() {
        assertEquals(List.of(ANCHORS), ReferenceFilter.filter(ALL, "anchor"));
    }

    /** A query matching tokens in several categories keeps each of those categories, in order. */
    @Test
    void matchesAcrossCategoriesKeepOriginalOrder() {
        // "o" appears in both anchor meanings, in "word", and in "Zero", but not in "A digit".
        List<ReferenceCategory> result = ReferenceFilter.filter(ALL, "o");

        assertEquals(List.of(ANCHORS, new ReferenceCategory("Character classes", List.of(WORD)), QUANTIFIERS), result);
    }

    /** Surrounding spaces in the query are ignored. */
    @Test
    void surroundingSpacesAreIgnored() {
        assertEquals(List.of(QUANTIFIERS), ReferenceFilter.filter(ALL, "  zero  "));
    }

    /** A query matching nothing returns an empty list, so the screen shows its empty state. */
    @Test
    void noMatchesReturnsEmptyList() {
        assertTrue(ReferenceFilter.filter(ALL, "xyzzy").isEmpty());
    }

    /** A null query is a programming error. */
    @Test
    void nullQueryThrows() {
        assertThrows(NullPointerException.class, () -> ReferenceFilter.filter(ALL, null));
    }

    /** Against the bundled content, "anchor" leaves only the Anchors category (R-1 passing criterion). */
    @Test
    void bundledContentAnchorSearchShowsOnlyAnchors() {
        List<ReferenceCategory> bundled = new JsonContentLoader().loadReferenceCategories();

        List<ReferenceCategory> result = ReferenceFilter.filter(bundled, "anchor");

        assertEquals(
                List.of("Anchors"),
                result.stream().map(ReferenceCategory::category).toList());
    }
}
