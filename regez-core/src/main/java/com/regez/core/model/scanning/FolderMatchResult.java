package com.regez.core.model.scanning;

import java.util.List;

/**
 * Purpose: Holds the result of the match stage, containing
 *          per-file match results and aggregate counts derived
 *          from the results list.
 */
public class FolderMatchResult {

    private final List<FileMatchResult> fileResults;
    private final int filesMatched;
    private final long totalMatches;

    /**
     * Constructs a FolderMatchResult. Summary counts are derived
     * from the file results list.
     *
     * @param fileResults per-file match results
     * @throws IllegalArgumentException if fileResults is null
     */
    public FolderMatchResult(List<FileMatchResult> fileResults) {
        if (fileResults == null) {
            throw new IllegalArgumentException("File results must not be null");
        }
        this.fileResults = List.copyOf(fileResults);

        int matched = 0;
        long total = 0;

        for (FileMatchResult result : this.fileResults) {
            if (result.isReadError()) {
                continue;
            }
            if (!result.getMatchResult().isError() && result.getMatchResult().getTotalCount() > 0) {
                matched++;
                total += result.getMatchResult().getTotalCount();
            }
        }

        this.filesMatched = matched;
        this.totalMatches = total;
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
