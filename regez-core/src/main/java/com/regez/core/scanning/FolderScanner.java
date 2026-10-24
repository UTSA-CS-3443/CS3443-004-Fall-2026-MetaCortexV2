package com.regez.core.scanning;

import java.nio.file.Path;

/**
 * Purpose: Defines operations for scanning a folder tree and
 *          matching a pattern against cached file contents.
 *          The two-stage design enumerates and reads files once,
 *          then reruns matching on cached content when the
 *          pattern changes.
 */
public interface FolderScanner {

    /**
     * Scans the specified folder: enumerates files recursively,
     * reads their contents, and caches them. Skipped files carry
     * a reason. Reports progress through the listener.
     *
     * @param folder the root folder to scan
     * @param listener the callback for scan progress
     * @return a ScanResult with all entries and summary counts
     * @throws IllegalArgumentException if folder is null
     */
    ScanResult scan(Path folder, ScanProgressListener listener);

    /**
     * Runs the given pattern against cached file contents from
     * the last scan. Files not in the cache are re-read from
     * disk. Reports progress through the listener.
     *
     * @param regex the regular expression to match
     * @param flags bitwise OR of Pattern flag constants
     * @param listener the callback for match progress
     * @return a FolderMatchResult with per-file results
     * @throws IllegalStateException if no scan has been run
     */
    FolderMatchResult match(String regex, int flags, ScanProgressListener listener);

    /**
     * Cancels the current scan or match operation. The cancelled
     * operation returns its partial results.
     */
    void cancel();
}
