/* *************************************************
 *  Purpose: Groups reference tokens under a named
 *           category for display on the Reference
 *           screen.
 ************************************************* */
package com.regez.core.model.content;

import java.util.List;

/**
 * A named group of reference tokens.
 *
 * @param category the display name of this category
 * @param tokens the tokens in this category
 */
public record ReferenceCategory(String category, List<ReferenceToken> tokens) {

    /**
     * Validates the category and copies its token list.
     *
     * @throws IllegalArgumentException if category is null or blank, or
     *     tokens is null or empty
     */
    public ReferenceCategory {
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("Category name must not be null or blank");
        }
        if (tokens == null || tokens.isEmpty()) {
            throw new IllegalArgumentException("Tokens must not be null or empty");
        }
        tokens = List.copyOf(tokens);
    }
}
