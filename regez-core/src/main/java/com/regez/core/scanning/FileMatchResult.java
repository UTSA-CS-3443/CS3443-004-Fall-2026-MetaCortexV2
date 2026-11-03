package com.regez.core.scanning;

import com.regez.core.matching.MatchServiceResult;
import java.nio.file.Path;

/**
 * Purpose: Pairs a scanned file's relative path with its
 *          match result from the match stage.
 */
public class FileMatchResult {

    private final Path relativePath;
    private final MatchServiceResult matchResult;
    private final String readError;

    /**
     * Constructs a FileMatchResult.
     *
     * @param relativePath path relative to the scanned root
     * @param matchResult the match result for this file
     * @throws IllegalArgumentException if either argument is null
     */
    public FileMatchResult(Path relativePath, MatchServiceResult matchResult) {
        this(relativePath, matchResult, null);
    }

    /**
     * Constructs a FileMatchResult with a read error.
     *
     * @param relativePath path relative to the scanned root
     * @param readError description of the read failure
     * @throws IllegalArgumentException if relativePath is null
     */
    public FileMatchResult(Path relativePath, String readError) {
        this(relativePath, null, readError);
    }

    private FileMatchResult(Path relativePath, MatchServiceResult matchResult, String readError) {
        if (relativePath == null) {
            throw new IllegalArgumentException("Relative path must not be null");
        }
        this.relativePath = relativePath;
        this.matchResult = matchResult;
        this.readError = readError;
    }

    /**
     * Returns the path relative to the scanned root folder.
     *
     * @return the relative path
     */
    public Path getRelativePath() {
        return relativePath;
    }

    /**
     * Returns the match result for this file.
     *
     * @return the match result
     */
    public MatchServiceResult getMatchResult() {
        return matchResult;
    }

    /**
     * Returns the read error message, or null if the file
     * was read successfully.
     *
     * @return the read error message, or null
     */
    public String getReadError() {
        return readError;
    }

    /**
     * Returns whether this result represents a read failure.
     *
     * @return true if the file could not be read
     */
    public boolean isReadError() {
        return readError != null;
    }
}
