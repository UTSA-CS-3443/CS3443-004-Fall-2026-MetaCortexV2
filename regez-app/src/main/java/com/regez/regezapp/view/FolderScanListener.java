/* *************************************************
 *  Purpose: The folder scan results the Folder mode
 *           pane shows, delivered to it by the scan
 *           the Workspace controller runs.
 ************************************************* */

package com.regez.regezapp.view;

import com.regez.core.model.scanning.FolderMatchResult;
import com.regez.core.model.scanning.ScanResult;
import java.nio.file.Path;

/**
 * Receives scan and match results on the UI executor. For each folder
 * the calls arrive in order: scan started, scan progress, scan finished,
 * then match started, match progress, match finished for each pattern.
 * A failure can end either stage. Results of a superseded run are never
 * delivered.
 */
public interface FolderScanListener {

    /**
     * A scan began; progress is indeterminate until it ends.
     *
     * @param folder the folder being scanned
     */
    void onScanStarted(Path folder);

    /**
     * Reports how far the scan has got. The total is not known until the
     * scan ends.
     *
     * @param filesRead files read so far
     */
    void onScanProgress(int filesRead);

    /**
     * The scan finished; a match with the current pattern follows.
     *
     * @param folder the folder that was scanned
     * @param result every file and folder found, with skip reasons
     */
    void onScanFinished(Path folder, ScanResult result);

    /** A match began, for a new scan or a new pattern. */
    void onMatchStarted();

    /**
     * Reports how far the match has got.
     *
     * @param processed files matched so far
     * @param total files to match
     */
    void onMatchProgress(int processed, int total);

    /**
     * The match finished.
     *
     * @param result the matches in each file
     */
    void onMatchFinished(FolderMatchResult result);

    /**
     * A stage threw unexpectedly.
     *
     * @param message what went wrong; safe to show
     */
    void onFailure(String message);
}
