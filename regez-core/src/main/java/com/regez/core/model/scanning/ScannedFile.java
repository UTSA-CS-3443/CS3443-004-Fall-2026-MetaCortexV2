package com.regez.core.model.scanning;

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

    private ScannedFile(Path relativePath, boolean directory, SkipReason skipReason, String content) {
        if (relativePath == null) {
            throw new IllegalArgumentException("Relative path must not be null");
        }
        this.relativePath = relativePath;
        this.directory = directory;
        this.skipReason = skipReason;
        this.content = content;
    }

    /**
     * Creates a directory entry.
     *
     * @param relativePath path relative to the scanned root
     * @return a directory entry with no content
     */
    public static ScannedFile directory(Path relativePath) {
        return new ScannedFile(relativePath, true, null, null);
    }

    /**
     * Creates a readable file entry with cached content.
     *
     * @param relativePath path relative to the scanned root
     * @param content the cached file content, or null if past
     *                the cache cap
     * @return a readable file entry
     */
    public static ScannedFile file(Path relativePath, String content) {
        return new ScannedFile(relativePath, false, null, content);
    }

    /**
     * Creates a skipped entry with the given reason.
     *
     * @param relativePath path relative to the scanned root
     * @param directory true if this entry is a directory
     * @param reason the reason this entry was skipped
     * @return a skipped entry
     * @throws IllegalArgumentException if reason is null
     */
    public static ScannedFile skipped(Path relativePath, boolean directory, SkipReason reason) {
        if (reason == null) {
            throw new IllegalArgumentException("Skip reason must not be null");
        }
        return new ScannedFile(relativePath, directory, reason, null);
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
