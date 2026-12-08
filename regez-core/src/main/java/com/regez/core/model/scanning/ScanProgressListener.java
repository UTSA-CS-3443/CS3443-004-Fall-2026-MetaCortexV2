package com.regez.core.model.scanning;

/**
 * Purpose: Callback interface for reporting progress during
 *          folder scanning and matching operations.
 */
public interface ScanProgressListener {

    /**
     * Called when progress advances during a scan or match.
     *
     * @param filesProcessed number of files processed so far
     * @param totalFiles total number of files to process
     */
    void onProgress(int filesProcessed, int totalFiles);
}
