/* *************************************************
 *  Purpose: Narrows the Reference screen's token
 *           categories to those matching a search
 *           query (REF-3).
 ************************************************* */

package com.regez.regezapp.reference;

import com.regez.core.content.ReferenceCategory;
import com.regez.core.content.ReferenceToken;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Filters reference categories by a case-insensitive search query.
 *
 * <p>A token is kept when the query appears in its token text or its
 * meaning. A category whose own name contains the query is kept whole,
 * so searching "anchor" shows every anchor even though no anchor's
 * meaning uses that word. Categories left with no tokens are dropped.
 */
final class ReferenceFilter {

    private ReferenceFilter() {}

    /**
     * Returns the categories and tokens that match a query, in their
     * original order.
     *
     * @param categories the full list of categories
     * @param query the search text; surrounding whitespace is ignored and
     *     a blank query matches everything
     * @return the matching categories, each holding only its matching
     *     tokens unless its name matched; empty if nothing matches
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
            if (contains(category.category(), needle)) {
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
     * Checks whether text contains an already lower-cased query, ignoring case.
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
