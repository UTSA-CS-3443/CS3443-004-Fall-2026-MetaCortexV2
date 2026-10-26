/* *************************************************
 *  Purpose: Represents a single token entry on the
 *           Reference screen.
 ************************************************* */
package com.regez.core.content;

/**
 * A regex token with its meaning and optional insert text.
 *
 * @param token the token string (e.g. "\\d")
 * @param meaning the plain-English description
 * @param insert the text to insert on click, or null to insert the token itself
 */
public record ReferenceToken(String token, String meaning, String insert) {

    public ReferenceToken {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Token must not be null or blank");
        }
        if (meaning == null || meaning.isBlank()) {
            throw new IllegalArgumentException("Meaning must not be null or blank");
        }
    }

    /**
     * @param token the token string
     * @param meaning the plain-English description
     */
    public ReferenceToken(String token, String meaning) {
        this(token, meaning, null);
    }
}
