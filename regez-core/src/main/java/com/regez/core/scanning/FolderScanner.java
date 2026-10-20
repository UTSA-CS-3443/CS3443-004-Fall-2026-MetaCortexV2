package com.regez.core.scanning;

import java.nio.file.Path;

/**
 * Defines operations for scanning a folder and reporting scan progress.
 *
 * <p>Implementations may provide simulated results or perform actual
 * filesystem scanning.
 */
public interface FolderScanner {

    /**
     * Scans the specified folder and returns a summary of the results.
     *
     * @param folder the path to the folder to scan
     * @param listener the callback used to report scanning progress
     * @return a ScanResult containing the number of files scanned,
     *         files matched, and total matches
     */
    ScanResult scanFolder(Path folder, ScanProgressListener listener);
}
