package com.regez.core.scanning;

import java.util.List;

/**
 * Purpose: Holds the result of the match stage, containing
 *          per-file match results and aggregate counts.
 */
public class FolderMatchResult {

    private final List<FileMatchResult> fileResults;
    private final int filesMatched;
    private final long totalMatches;

    /**
     * Constructs a FolderMatchResult.
     *
     * @param fileResults per-file match results
     * @param filesMatched count of files with at least one match
     * @param totalMatches total matches across all files
     * @throws IllegalArgumentException if fileResults is null
     */
    public FolderMatchResult(List<FileMatchResult> fileResults, int filesMatched, long totalMatches) {
        if (fileResults == null) {
            throw new IllegalArgumentException("File results must not be null");
        }
        this.fileResults = List.copyOf(fileResults);
        this.filesMatched = filesMatched;
        this.totalMatches = totalMatches;
    }

    /**
     * Returns per-file match results.
     *
     * @return an unmodifiable list of file match results
     */
    public List<FileMatchResult> getFileResults() {
        return fileResults;
    }

    /**
     * Returns the count of files with at least one match.
     *
     * @return the matched file count
     */
    public int getFilesMatched() {
        return filesMatched;
    }

    /**
     * Returns the total match count across all files.
     *
     * @return the total matches
     */
    public long getTotalMatches() {
        return totalMatches;
    }
}
