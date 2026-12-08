/* *************************************************
 *  Purpose: Pins the bundled reference content to
 *           the spec: the six categories in order
 *           (REF-2) and the corrected wording for
 *           ^, $, and . (REF-6).
 ************************************************* */

package com.regez.core.model.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class BundledReferenceContentTest {

    private static final List<String> SPEC_CATEGORIES =
            List.of("Character classes", "Quantifiers", "Anchors", "Escapes", "Groups and lookaround", "Flags");

    private final List<ReferenceCategory> categories = new JsonContentLoader().loadReferenceCategories();

    /** The six spec categories appear, in spec order, with no extras. */
    @Test
    void bundledContentHasSixSpecCategoriesInOrder() {
        assertEquals(
                SPEC_CATEGORIES,
                categories.stream().map(ReferenceCategory::category).toList());
    }

    /** ^ means start of input, matching each line only with (?m). */
    @Test
    void caretMeansStartOfInputUnlessMultiline() {
        String meaning = meaningOf("^");

        assertTrue(meaning.contains("Start of input"), meaning);
        assertTrue(meaning.contains("(?m)"), meaning);
    }

    /** $ means end of input, matching each line only with (?m). */
    @Test
    void dollarMeansEndOfInputUnlessMultiline() {
        String meaning = meaningOf("$");

        assertTrue(meaning.contains("End of input"), meaning);
        assertTrue(meaning.contains("(?m)"), meaning);
    }

    /** . excludes line breaks unless (?s) is on. */
    @Test
    void dotExcludesLineBreaksUnlessDotall() {
        String meaning = meaningOf(".");

        assertTrue(meaning.contains("line break"), meaning);
        assertTrue(meaning.contains("(?s)"), meaning);
    }

    /**
     * Finds the meaning of a token anywhere in the bundled content.
     *
     * @param token the token text
     * @return its meaning
     * @throws AssertionError if the token is missing
     */
    private String meaningOf(String token) {
        return categories.stream()
                .flatMap(category -> category.tokens().stream())
                .filter(entry -> entry.token().equals(token))
                .map(ReferenceToken::meaning)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Token not in bundled reference: " + token));
    }
}
