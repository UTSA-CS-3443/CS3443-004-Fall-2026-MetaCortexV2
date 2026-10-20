package com.regez.core.storage;

import java.nio.file.Path;

public class StubSettings implements Settings {

    private int lastFlags = 0;
    private Path lastFolder = Path.of(System.getProperty("user.home"));

    @Override
    public int getLastFlags() {
        return lastFlags;
    }

    @Override
    public void setLastFlags(int flags) {
        this.lastFlags = flags;
    }

    @Override
    public Path getLastFolder() {
        return lastFolder;
    }

    @Override
    public void setLastFolder(Path folder) {
        this.lastFolder = folder;
    }
}
