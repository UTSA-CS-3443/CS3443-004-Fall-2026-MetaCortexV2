package com.regez.core.scanning;

import java.nio.file.Path;

public class StubFolderScanner implements FolderScanner {

    @Override
    public ScanResult scanFolder(Path folder, ScanProgressListener listener) {

        if (listener != null) {
            listener.onProgress(0, 10);
            listener.onProgress(5, 10);
            listener.onProgress(10, 10);
        }

        return new ScanResult(10, 3, 7);
    }
}
