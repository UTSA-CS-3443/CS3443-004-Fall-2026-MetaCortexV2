/* *************************************************
 *  Purpose: Narrows the Reference screen's token
 *           categories to those matching a search
 *           query (REF-3).
 ************************************************* */

package com.regez.regezapp.reference;

import com.regez.core.model.content.ReferenceCategory;
import com.regez.core.model.content.ReferenceToken;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Filters reference categories by a case-insensitive search query.
 *
 * <p>A token is kept when the query appears anywhere in its token text
 * or its meaning. A category is kept whole when one of the words in its
 * name starts with the query, so searching a category name such as
 * "anchor" shows all its tokens even when their meanings don't use that
 * word. Matching names only at word starts stops a short query like "s"
 * from matching every name. Categories left with no tokens are dropped.
 * The query is always plain text, never a regular expression.
 */
final class ReferenceFilter {

    /**
     * Splits a category name into words. A single plain character makes
     * {@link String#split} skip the regex engine, which app code must not use.
     */
    private static final String WORD_SEPARATOR = " ";

    /** Not instantiable; use {@link #filter}. */
    private ReferenceFilter() {}

    /**
     * Returns the categories and tokens that match a query, in their
     * original order.
     *
     * @param categories the full list of categories
     * @param query the search text; surrounding whitespace is ignored and
     *     a blank query matches everything
     * @return the matching categories, each holding only its matching
     *     tokens unless a word in its name matched; empty if nothing matches
     * @throws NullPointerException if categories or query is null
     */
    static List<ReferenceCategory> filter(List<ReferenceCategory> categories, String query) {
        Objects.requireNonNull(categories, "categories");
        String needle = normalize(Objects.requireNonNull(query, "query").strip());
        if (needle.isEmpty()) {
            return List.copyOf(categories);
        }
        List<ReferenceCategory> result = new ArrayList<>();
        for (ReferenceCategory category : categories) {
            if (isNameMatch(category.category(), needle)) {
                result.add(category);
                continue;
            }
            List<ReferenceToken> hits = category.tokens().stream()
                    .filter(token -> isTokenMatch(token, needle))
                    .toList();
            if (!hits.isEmpty()) {
                result.add(new ReferenceCategory(category.category(), hits));
            }
        }
        return List.copyOf(result);
    }

    /**
     * Checks whether the query is the start of any word in a category name,
     * or of the whole name when the query has several words.
     *
     * @param name the category name
     * @param needle the lower-cased query
     * @return true if the name, or one of its words, starts with the query
     */
    private static boolean isNameMatch(String name, String needle) {
        String lowerName = normalize(name);
        if (lowerName.startsWith(needle)) {
            return true;
        }
        for (String word : lowerName.split(WORD_SEPARATOR)) {
            if (word.startsWith(needle)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks whether a token's text or meaning contains the query.
     *
     * @param token the token to test
     * @param needle the lower-cased query
     * @return true if either field contains the query
     */
    private static boolean isTokenMatch(ReferenceToken token, String needle) {
        return contains(token.token(), needle) || contains(token.meaning(), needle);
    }

    /**
     * Checks whether text, lower-cased here, contains the query. The query
     * must already be lower-cased.
     *
     * @param text the text to search
     * @param needle the lower-cased query
     * @return true if the text contains the query
     */
    private static boolean contains(String text, String needle) {
        return normalize(text).contains(needle);
    }

    /**
     * Lower-cases text without depending on the user's locale.
     *
     * @param text the text to lower-case
     * @return the lower-cased text
     */
    private static String normalize(String text) {
        return text.toLowerCase(Locale.ROOT);
    }
}
