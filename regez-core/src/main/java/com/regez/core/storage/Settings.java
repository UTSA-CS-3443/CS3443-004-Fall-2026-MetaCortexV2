package com.regez.core.storage;

import java.nio.file.Path;

public interface Settings {

    int getLastFlags();

    void setLastFlags(int flags);

    Path getLastFolder();

    void setLastFolder(Path folder);
}
