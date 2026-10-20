package com.regez.core.scanning;

public interface ScanProgressListener {

    void onProgress(int filesScanned, int totalFiles);
}
