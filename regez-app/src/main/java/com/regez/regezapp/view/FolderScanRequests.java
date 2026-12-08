/* *************************************************
 *  Purpose: What the Folder mode pane asks of the
 *           folder scan: scan a chosen folder, rescan
 *           it, rematch a new pattern, and read one
 *           file for the file view.
 ************************************************* */

package com.regez.regezapp.view;

import com.regez.core.model.scanning.FileContent;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * The requests the Folder mode pane sends to the scan that feeds it. The
 * Workspace controller supplies the implementation, so the pane never
 * builds or runs a scan itself. Every method returns at once; the work
 * happens in the background and its results arrive through
 * {@link FolderScanListener}.
 */
public interface FolderScanRequests {

    /**
     * Scans a folder, replacing any scan or match in flight, then matches
     * the current pattern against it.
     *
     * @param folder the folder to read
     * @throws IllegalArgumentException if folder is null
     */
    void scan(Path folder);

    /** Rereads the current folder from disk. Does nothing if no folder is chosen. */
    void rescan();

    /**
     * Sets the pattern the folder's files are matched against, rerunning
     * the match stage if a scan is ready.
     *
     * @param regex the pattern; null is treated as empty
     * @param flags Pattern flag bitmask
     */
    void setPattern(String regex, int flags);

    /**
     * Fetches a file's text for the file view without blocking the caller.
     *
     * @param relativePath path relative to the chosen folder
     * @param onResult receives the text or an error message on the UI thread
     */
    void readContentAsync(Path relativePath, Consumer<FileContent> onResult);
}
