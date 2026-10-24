package com.regez.core.scanning;

import java.util.List;

/**
 * Purpose: Holds the result of the scan stage (enumerate and
 *          read). Contains every file and directory encountered,
 *          with skip reasons for rejected entries, and summary
 *          counts.
 */
public class ScanResult {

    private final List<ScannedFile> entries;
    private final int filesScanned;
    private final int filesSkipped;
    private final boolean fileCapReached;

    /**
     * Constructs a ScanResult.
     *
     * @param entries every file and directory encountered
     * @param filesScanned count of files successfully read
     * @param filesSkipped count of files or folders skipped
     * @param fileCapReached true if the 10,000-file cap stopped
     *                       the walk
     * @throws IllegalArgumentException if entries is null
     */
    public ScanResult(List<ScannedFile> entries, int filesScanned, int filesSkipped, boolean fileCapReached) {
        if (entries == null) {
            throw new IllegalArgumentException("Entries must not be null");
        }
        this.entries = List.copyOf(entries);
        this.filesScanned = filesScanned;
        this.filesSkipped = filesSkipped;
        this.fileCapReached = fileCapReached;
    }

    /**
     * Returns an unmodifiable list of all scanned entries.
     *
     * @return the scanned entries
     */
    public List<ScannedFile> getEntries() {
        return entries;
    }

    /**
     * Returns the number of files successfully read.
     *
     * @return the scanned file count
     */
    public int getFilesScanned() {
        return filesScanned;
    }

    /**
     * Returns the number of files or folders skipped.
     *
     * @return the skipped count
     */
    public int getFilesSkipped() {
        return filesSkipped;
    }

    /**
     * Returns whether the 10,000-file cap was reached.
     *
     * @return true if the walk was stopped by the cap
     */
    public boolean isFileCapReached() {
        return fileCapReached;
    }
}
