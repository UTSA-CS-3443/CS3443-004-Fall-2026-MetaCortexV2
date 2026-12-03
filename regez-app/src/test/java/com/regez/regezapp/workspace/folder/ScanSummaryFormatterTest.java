/* *************************************************
 *  Purpose: Tests the Folder mode footer text, the
 *           file-cap warning, and match totals.
 ************************************************* */

package com.regez.regezapp.workspace.folder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.regez.core.model.scanning.FolderTreeBuilder;
import com.regez.core.model.scanning.FolderTreeNode;
import com.regez.core.model.scanning.ScannedFile;
import com.regez.core.model.scanning.SkipReason;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScanSummaryFormatterTest {

    private static FolderTreeNode tree(int files, int overSize, int binary) {
        List<ScannedFile> entries = new ArrayList<>();
        for (int i = 0; i < files; i++) {
            entries.add(ScannedFile.file(Path.of("f" + i + ".txt"), "x"));
        }
        for (int i = 0; i < overSize; i++) {
            entries.add(ScannedFile.skipped(Path.of("big" + i), false, SkipReason.OVER_SIZE_LIMIT));
        }
        for (int i = 0; i < binary; i++) {
            entries.add(ScannedFile.skipped(Path.of("bin" + i), false, SkipReason.BINARY));
        }
        return FolderTreeBuilder.build("root", entries);
    }

    @Test
    void formatMatchesTheSpecExample() {
        assertEquals(
                "840 files scanned, 12 skipped (3 over 2 MB, 9 binary)", ScanSummaryFormatter.format(tree(840, 3, 9)));
    }

    @Test
    void formatOmitsSkipClauseWhenNothingWasSkipped() {
        assertEquals("5 files scanned", ScanSummaryFormatter.format(tree(5, 0, 0)));
    }

    @Test
    void formatUsesSingularForOneFile() {
        assertEquals("1 file scanned", ScanSummaryFormatter.format(tree(1, 0, 0)));
    }

    @Test
    void formatHandlesAnEmptyFolder() {
        assertEquals("0 files scanned", ScanSummaryFormatter.format(tree(0, 0, 0)));
    }

    @Test
    void formatCountsSkippedFoldersButNotPlainFolders() {
        FolderTreeNode root = FolderTreeBuilder.build(
                "root",
                List.of(
                        ScannedFile.directory(Path.of("src")),
                        ScannedFile.file(Path.of("src/a.txt"), "x"),
                        ScannedFile.skipped(Path.of("node_modules"), true, SkipReason.EXCLUDED_FOLDER),
                        ScannedFile.skipped(Path.of(".git"), true, SkipReason.HIDDEN)));

        assertEquals("1 file scanned, 2 skipped (1 hidden, 1 excluded folder)", ScanSummaryFormatter.format(root));
    }

    @Test
    void formatCountsAFolderThatFailedToListOnce() {
        FolderTreeNode root = FolderTreeBuilder.build(
                "root",
                List.of(
                        ScannedFile.directory(Path.of("locked")),
                        ScannedFile.skipped(Path.of("locked"), true, SkipReason.READ_ERROR)));

        assertEquals("0 files scanned, 1 skipped (1 read error)", ScanSummaryFormatter.format(root));
    }

    @Test
    void capWarningNamesTheLimit() {
        assertEquals(
                "File limit reached: only the first 10,000 files were scanned.",
                ScanSummaryFormatter.capWarning(10_000));
    }

    @Test
    void matchTotalsPluralises() {
        assertEquals("1 match in 1 file", ScanSummaryFormatter.matchTotals(1, 1));
        assertEquals("12 matches in 3 files", ScanSummaryFormatter.matchTotals(12, 3));
        assertEquals("0 matches in 0 files", ScanSummaryFormatter.matchTotals(0, 0));
    }

    @Test
    void nullRootIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> ScanSummaryFormatter.format(null));
    }
}
