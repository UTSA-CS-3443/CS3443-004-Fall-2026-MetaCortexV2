/* *************************************************
 *  Purpose: Tests ReferenceFilter, which narrows
 *           the Reference screen's categories to
 *           the tokens matching a search (REF-3).
 ************************************************* */

package com.regez.regezapp.reference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.model.content.JsonContentLoader;
import com.regez.core.model.content.ReferenceCategory;
import com.regez.core.model.content.ReferenceToken;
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
        // "or" starts no word in any category name, so only token matches count:
        // "word" in Character classes and "Zero or more" in Quantifiers.
        List<ReferenceCategory> result = ReferenceFilter.filter(ALL, "or");

        assertEquals(List.of(new ReferenceCategory("Character classes", List.of(WORD)), QUANTIFIERS), result);
    }

    /** A query matching a later word of a category name keeps that whole category. */
    @Test
    void categoryNameMatchesStartOfLaterWord() {
        assertEquals(List.of(CLASSES), ReferenceFilter.filter(ALL, "class"));
    }

    /** A query spanning several words matches the start of a category name. */
    @Test
    void multiWordQueryMatchesStartOfCategoryName() {
        assertEquals(List.of(CLASSES), ReferenceFilter.filter(ALL, "character cl"));
    }

    /** Category-name matching ignores case. */
    @Test
    void categoryNameMatchIsCaseInsensitive() {
        assertEquals(List.of(ANCHORS), ReferenceFilter.filter(ALL, "ANCHORS"));
    }

    /** A query inside a word of a category name, not at its start, does not keep the category. */
    @Test
    void categoryNameDoesNotMatchMidWord() {
        assertTrue(ReferenceFilter.filter(ALL, "nchor").isEmpty());
    }

    /** A single letter narrows by tokens instead of keeping every category whose name contains it. */
    @Test
    void singleLetterDoesNotKeepCategoriesByName() {
        // Every fixture category name contains an "s", but only "Start of input" matches as a token.
        assertEquals(List.of(new ReferenceCategory("Anchors", List.of(CARET))), ReferenceFilter.filter(ALL, "s"));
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

    /** A null category list is a programming error. */
    @Test
    void nullCategoriesThrows() {
        assertThrows(NullPointerException.class, () -> ReferenceFilter.filter(null, "a"));
    }

    /** Characters with meaning in regex are matched as plain text. */
    @Test
    void regexMetacharacterQueryMatchesLiterally() {
        List<ReferenceCategory> result = ReferenceFilter.filter(bundled(), "(?");

        assertEquals(List.of("Character classes", "Anchors", "Groups and lookaround", "Flags"), names(result));
    }

    /** An unbalanced bracket, which would not compile as a regex, filters without throwing. */
    @Test
    void unbalancedBracketQueryMatchesLiterally() {
        assertEquals(List.of("Character classes"), names(ReferenceFilter.filter(bundled(), "[")));
    }

    /** Against the bundled content, "anchor" leaves only the Anchors category (REF-3). */
    @Test
    void bundledContentAnchorSearchShowsOnlyAnchors() {
        List<ReferenceCategory> result = ReferenceFilter.filter(bundled(), "anchor");

        assertEquals(List.of("Anchors"), names(result));
    }

    /**
     * Loads the reference content bundled with the app.
     *
     * @return the bundled categories
     */
    private static List<ReferenceCategory> bundled() {
        return new JsonContentLoader().loadReferenceCategories();
    }

    /**
     * Lists category names, for readable assertions.
     *
     * @param categories the categories
     * @return their names in order
     */
    private static List<String> names(List<ReferenceCategory> categories) {
        return categories.stream().map(ReferenceCategory::category).toList();
    }
}
