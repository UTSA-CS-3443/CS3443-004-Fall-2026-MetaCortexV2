package com.regez.core.storage;

import java.util.List;

public interface PatternStore {

    void savePattern(String name, String regex);

    String getPattern(String name);

    List<String> getSavedPatternNames();

    void deletePattern(String name);
}
