package com.regez.core.scanning;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class StubFolderScannerTest {

    @Test
    void returnsExpectedStubResults() {
        FolderScanner scanner = new StubFolderScanner();

        ScanResult result = scanner.scanFolder(Path.of("."), (filesScanned, totalFiles) -> {});

        assertEquals(10, result.filesScanned());
        assertEquals(3, result.filesMatched());
        assertEquals(7, result.totalMatches());
    }

    @Test
    void reportsScanProgress() {
        FolderScanner scanner = new StubFolderScanner();

        List<Integer> progress = new ArrayList<>();

        scanner.scanFolder(Path.of("."), (filesScanned, totalFiles) -> progress.add(filesScanned));

        assertEquals(List.of(0, 5, 10), progress);
    }
}
