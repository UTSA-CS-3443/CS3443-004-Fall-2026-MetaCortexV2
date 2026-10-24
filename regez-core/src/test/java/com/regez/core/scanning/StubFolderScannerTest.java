package com.regez.core.scanning;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Purpose: Tests for StubFolderScanner verifying canned
 *          data and progress reporting.
 */
class StubFolderScannerTest {

    @Test
    void scanReturnsExpectedStubResults() {
        FolderScanner scanner = new StubFolderScanner();

        ScanResult result = scanner.scan(Path.of("."), (filesScanned, totalFiles) -> {});

        assertEquals(10, result.getFilesScanned());
        assertEquals(2, result.getFilesSkipped());
        assertFalse(result.isFileCapReached());
        assertEquals(1, result.getEntries().size());
    }

    @Test
    void scanReportsScanProgress() {
        FolderScanner scanner = new StubFolderScanner();

        List<Integer> progress = new ArrayList<>();

        scanner.scan(Path.of("."), (filesScanned, totalFiles) -> progress.add(filesScanned));

        assertEquals(List.of(0, 5, 10), progress);
    }

    @Test
    void matchReturnsEmptyResult() {
        FolderScanner scanner = new StubFolderScanner();
        scanner.scan(Path.of("."), null);

        FolderMatchResult result = scanner.match("test", 0, null);

        assertEquals(0, result.getFilesMatched());
        assertEquals(0, result.getTotalMatches());
    }
}
