/* *************************************************
 *  Purpose: Builds the Folder mode footer text, e.g.
 *           "840 files scanned, 12 skipped (3 over
 *           2 MB, 9 binary)", and the file-cap warning.
 ************************************************* */

package com.regez.regezapp.workspace.folder;

import com.regez.core.model.scanning.FolderTreeNode;
import com.regez.core.model.scanning.SkipReason;
import java.util.EnumMap;
import java.util.Map;
import java.util.StringJoiner;

/**
 * Formats scan totals for the footer. Counts come from the tree, not
 * ScanResult, so skipped folders (hidden, node_modules, ...) are
 * included and a folder that failed to list is counted once.
 */
public final class ScanSummaryFormatter {

    private ScanSummaryFormatter() {}

    /**
     * @param root the scanned tree
     * @return e.g. "840 files scanned, 12 skipped (3 over 2 MB, 9 binary)"
     * @throws IllegalArgumentException if root is null
     */
    public static String format(FolderTreeNode root) {
        if (root == null) {
            throw new IllegalArgumentException("Root must not be null");
        }
        Counts counts = new Counts();
        tally(root, counts);

        String scanned = counts.scanned + (counts.scanned == 1 ? " file scanned" : " files scanned");
        if (counts.skippedTotal == 0) {
            return scanned;
        }
        StringJoiner reasons = new StringJoiner(", ");
        for (Map.Entry<SkipReason, Integer> entry : counts.byReason.entrySet()) {
            reasons.add(entry.getValue() + " " + entry.getKey().getDisplayText());
        }
        return scanned + ", " + counts.skippedTotal + " skipped (" + reasons + ")";
    }

    /**
     * @param filesScanned files read when the walk stopped
     * @return the warning shown when the file cap ended the scan
     */
    public static String capWarning(int filesScanned) {
        return String.format("File limit reached: only the first %,d files were scanned.", filesScanned);
    }

    /**
     * @param totalMatches matches across all files
     * @param filesMatched files with at least one match
     * @return e.g. "12 matches in 3 files"
     */
    public static String matchTotals(long totalMatches, int filesMatched) {
        return totalMatches
                + (totalMatches == 1 ? " match in " : " matches in ")
                + filesMatched
                + (filesMatched == 1 ? " file" : " files");
    }

    private static void tally(FolderTreeNode node, Counts counts) {
        if (node.isSkipped()) {
            counts.skippedTotal++;
            counts.byReason.merge(node.getSkipReason(), 1, Integer::sum);
            return;
        }
        if (!node.isDirectory()) {
            counts.scanned++;
        }
        for (FolderTreeNode child : node.getChildren()) {
            tally(child, counts);
        }
    }

    private static final class Counts {
        int scanned;
        int skippedTotal;
        final Map<SkipReason, Integer> byReason = new EnumMap<>(SkipReason.class);
    }
}
