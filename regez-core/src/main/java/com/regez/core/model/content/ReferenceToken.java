/* *************************************************
 *  Purpose: Represents a single token entry on the
 *           Reference screen.
 ************************************************* */
package com.regez.core.model.content;

/**
 * A regex token with its meaning and optional insert text.
 *
 * @param token the token string (e.g. {@code \d})
 * @param meaning the plain-English description
 * @param insert the text to insert on click, or null to insert the token itself
 */
public record ReferenceToken(String token, String meaning, String insert) {

    /**
     * Validates the token.
     *
     * @throws IllegalArgumentException if token or meaning is null or blank,
     *     or insert is present but blank
     */
    public ReferenceToken {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Token must not be null or blank");
        }
        if (meaning == null || meaning.isBlank()) {
            throw new IllegalArgumentException("Meaning must not be null or blank");
        }
        // A blank insert would insert nothing on click; only null falls back to the token.
        if (insert != null && insert.isBlank()) {
            throw new IllegalArgumentException("Insert must be null or non-blank");
        }
    }

    /**
     * Creates a token that inserts itself when clicked.
     *
     * @param token the token string
     * @param meaning the plain-English description
     */
    public ReferenceToken(String token, String meaning) {
        this(token, meaning, null);
    }
}
