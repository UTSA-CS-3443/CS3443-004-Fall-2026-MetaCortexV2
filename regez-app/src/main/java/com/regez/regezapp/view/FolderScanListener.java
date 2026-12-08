/* *************************************************
 *  Purpose: The folder scan results the Folder mode
 *           pane shows, delivered to it by the scan
 *           the Workspace controller runs.
 ************************************************* */

package com.regez.regezapp.view;

import com.regez.core.model.scanning.FolderMatchResult;
import com.regez.core.model.scanning.ScanResult;
import java.nio.file.Path;

/** Receives results on the UI executor. */
public interface FolderScanListener {

    /** A scan began; progress is indeterminate until it ends. */
    void onScanStarted(Path folder);

    /** @param filesRead files read so far */
    void onScanProgress(int filesRead);

    void onScanFinished(Path folder, ScanResult result);

    void onMatchStarted();

    void onMatchProgress(int processed, int total);

    void onMatchFinished(FolderMatchResult result);

    /** A stage threw unexpectedly; the message is safe to show. */
    void onFailure(String message);
}
