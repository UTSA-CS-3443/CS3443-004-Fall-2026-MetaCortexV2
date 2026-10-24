package com.regez.core.scanning;

/**
 * Purpose: Enumerates reasons a file or folder was skipped
 *          during a folder scan, for display in the tree.
 */
public enum SkipReason {
    HIDDEN("hidden"),
    EXCLUDED_FOLDER("excluded folder"),
    SYMLINK("symlink"),
    OVER_SIZE_LIMIT("over 2 MB"),
    BINARY("binary"),
    FILE_CAP_REACHED("file cap reached"),
    READ_ERROR("read error");

    private final String displayText;

    /**
     * @param displayText human-readable reason shown on hover
     */
    SkipReason(String displayText) {
        this.displayText = displayText;
    }

    /**
     * Returns the human-readable reason for display.
     *
     * @return the display text
     */
    public String getDisplayText() {
        return displayText;
    }
}
