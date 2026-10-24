package com.regez.core.scanning;

import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

/**
 * Purpose: Stub implementation of FolderScanner that returns
 *          canned data for UI development and testing.
 */
public class StubFolderScanner implements FolderScanner {

    @Override
    public ScanResult scan(Path folder, ScanProgressListener listener) {
        if (listener != null) {
            listener.onProgress(0, 10);
            listener.onProgress(5, 10);
            listener.onProgress(10, 10);
        }

        ScannedFile file = new ScannedFile(Path.of("example.txt"), false, null, "hello world");
        return new ScanResult(List.of(file), 10, 2, false);
    }

    @Override
    public FolderMatchResult match(String regex, int flags, ScanProgressListener listener) {
        return new FolderMatchResult(Collections.emptyList(), 0, 0);
    }

    @Override
    public void cancel() {
        // no-op for stub
    }
}
