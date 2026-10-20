package com.regez.core.scanning;

import java.nio.file.Path;

public interface FolderScanner {

    ScanResult scanFolder(Path folder, ScanProgressListener listener);
}
