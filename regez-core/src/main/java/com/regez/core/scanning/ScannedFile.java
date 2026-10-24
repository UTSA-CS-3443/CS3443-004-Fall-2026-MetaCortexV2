package com.regez.core.scanning;

import java.nio.file.Path;

/**
 * Purpose: Represents one file or directory encountered during
 *          a folder scan. Holds the relative path, whether it
 *          was skipped (and why), and cached content for
 *          readable files.
 */
public class ScannedFile {

    private final Path relativePath;
    private final boolean directory;
    private final SkipReason skipReason;
    private final String content;

    /**
     * Constructs a ScannedFile entry.
     *
     * @param relativePath path relative to the scanned root folder
     * @param directory true if this entry is a directory
     * @param skipReason the reason this entry was skipped, or null
     *                   if it was read successfully
     * @param content the cached file content, or null if skipped,
     *                a directory, or past the cache cap
     * @throws IllegalArgumentException if relativePath is null
     */
    public ScannedFile(Path relativePath, boolean directory, SkipReason skipReason, String content) {
        if (relativePath == null) {
            throw new IllegalArgumentException("Relative path must not be null");
        }
        this.relativePath = relativePath;
        this.directory = directory;
        this.skipReason = skipReason;
        this.content = content;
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
     * Returns whether this entry is a directory.
     *
     * @return true if a directory
     */
    public boolean isDirectory() {
        return directory;
    }

    /**
     * Returns the reason this entry was skipped, or null if it
     * was read successfully.
     *
     * @return the skip reason, or null
     */
    public SkipReason getSkipReason() {
        return skipReason;
    }

    /**
     * Returns whether this entry was skipped during the scan.
     *
     * @return true if skipped
     */
    public boolean isSkipped() {
        return skipReason != null;
    }

    /**
     * Returns the cached file content, or null if this entry is
     * skipped, a directory, or past the cache cap.
     *
     * @return the file content, or null
     */
    public String getContent() {
        return content;
    }
}
