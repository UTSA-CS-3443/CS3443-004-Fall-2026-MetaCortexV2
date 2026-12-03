package com.regez.core.model.scanning;

import com.regez.core.model.matching.MatchServiceResult;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * Purpose: Pairs a scanned file's relative path with its
 *          match result from the match stage, and the line
 *          number of each stored match.
 */
public class FileMatchResult {

    private final Path relativePath;
    private final MatchServiceResult matchResult;
    private final String readError;

    /** 1-based line of each stored match, by index; null when not recorded. */
    private final int[] matchLines;

    /**
     * Constructs a FileMatchResult without match line numbers.
     *
     * @param relativePath path relative to the scanned root
     * @param matchResult the match result for this file
     * @throws IllegalArgumentException if relativePath is null
     */
    public FileMatchResult(Path relativePath, MatchServiceResult matchResult) {
        this(relativePath, matchResult, null, null);
    }

    /**
     * Constructs a FileMatchResult with the line number of each
     * stored match, for the Matches panel (WS-30).
     *
     * @param relativePath path relative to the scanned root
     * @param matchResult the match result for this file
     * @param matchLines 1-based line of each match in
     *        matchResult.getMatches(), in the same order; copied
     * @throws IllegalArgumentException if any argument is null, or
     *         matchLines does not have one entry per stored match
     */
    public FileMatchResult(Path relativePath, MatchServiceResult matchResult, int[] matchLines) {
        this(relativePath, requireMatchResult(matchResult), null, copyLines(matchResult, matchLines));
    }

    /**
     * Constructs a FileMatchResult with a read error.
     *
     * @param relativePath path relative to the scanned root
     * @param readError description of the read failure
     * @throws IllegalArgumentException if relativePath is null
     */
    public FileMatchResult(Path relativePath, String readError) {
        this(relativePath, null, readError, null);
    }

    private FileMatchResult(Path relativePath, MatchServiceResult matchResult, String readError, int[] matchLines) {
        if (relativePath == null) {
            throw new IllegalArgumentException("Relative path must not be null");
        }
        this.relativePath = relativePath;
        this.matchResult = matchResult;
        this.readError = readError;
        this.matchLines = matchLines;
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
     * Returns the 1-based line number of a stored match.
     *
     * @param index index into getMatchResult().getMatches()
     * @return the match's line number, or -1 if line numbers
     *         were not recorded for this result
     * @throws IndexOutOfBoundsException if line numbers were
     *         recorded and index is out of range
     */
    public int getMatchLine(int index) {
        if (matchLines == null) {
            return -1;
        }
        return matchLines[index];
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

    private static MatchServiceResult requireMatchResult(MatchServiceResult matchResult) {
        if (matchResult == null) {
            throw new IllegalArgumentException("Match result must not be null");
        }
        return matchResult;
    }

    private static int[] copyLines(MatchServiceResult matchResult, int[] matchLines) {
        if (matchLines == null) {
            throw new IllegalArgumentException("Match lines must not be null");
        }
        int stored = matchResult.getMatches().size();
        if (matchLines.length != stored) {
            throw new IllegalArgumentException("Expected " + stored + " match lines but got " + matchLines.length);
        }
        return Arrays.copyOf(matchLines, matchLines.length);
    }
}
