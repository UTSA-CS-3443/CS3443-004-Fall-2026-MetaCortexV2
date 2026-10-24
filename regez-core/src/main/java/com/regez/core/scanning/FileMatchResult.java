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

    /**
     * Constructs a FileMatchResult.
     *
     * @param relativePath path relative to the scanned root
     * @param matchResult the match result for this file
     * @throws IllegalArgumentException if either argument is null
     */
    public FileMatchResult(Path relativePath, MatchServiceResult matchResult) {
        if (relativePath == null) {
            throw new IllegalArgumentException("Relative path must not be null");
        }
        if (matchResult == null) {
            throw new IllegalArgumentException("Match result must not be null");
        }
        this.relativePath = relativePath;
        this.matchResult = matchResult;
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
}
