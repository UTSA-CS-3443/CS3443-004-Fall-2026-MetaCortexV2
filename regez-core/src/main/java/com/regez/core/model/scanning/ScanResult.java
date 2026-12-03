package com.regez.core.model.scanning;

import java.util.List;

/**
 * Purpose: Holds the result of the scan stage (enumerate and
 *          read). Contains every file and directory encountered,
 *          with skip reasons for rejected entries, and summary
 *          counts derived from the entries list.
 */
public class ScanResult {

    private final List<ScannedFile> entries;
    private final int filesScanned;
    private final int filesSkipped;
    private final boolean fileCapReached;

    /**
     * Constructs a ScanResult. Summary counts are derived from
     * the entries list.
     *
     * @param entries every file and directory encountered
     * @param fileCapReached true if the scan stopped early
     *        because the file cap was hit
     * @throws IllegalArgumentException if entries is null
     */
    public ScanResult(List<ScannedFile> entries, boolean fileCapReached) {
        if (entries == null) {
            throw new IllegalArgumentException("Entries must not be null");
        }
        this.entries = List.copyOf(entries);

        int scanned = 0;
        int skipped = 0;

        for (ScannedFile entry : this.entries) {
            if (entry.isDirectory()) {
                continue;
            }
            if (entry.isSkipped()) {
                skipped++;
            } else {
                scanned++;
            }
        }

        this.filesScanned = scanned;
        this.filesSkipped = skipped;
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
     * Returns whether the scan hit the file cap, so the app can warn
     * that some files were not read (WS-6).
     *
     * @return true if the walk stopped reading files at the cap
     */
    public boolean isFileCapReached() {
        return fileCapReached;
    }
}
