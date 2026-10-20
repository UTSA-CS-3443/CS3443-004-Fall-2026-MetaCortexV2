package com.regez.core.storage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class StubPatternStore implements PatternStore {

    private final Map<String, String> patterns = new HashMap<>();

    public StubPatternStore() {
        patterns.put("Email", "[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}");
        patterns.put("Numbers", "\\d+");
    }

    @Override
    public void savePattern(String name, String regex) {
        patterns.put(name, regex);
    }

    @Override
    public String getPattern(String name) {
        return patterns.get(name);
    }

    @Override
    public List<String> getSavedPatternNames() {
        return new ArrayList<>(patterns.keySet());
    }

    @Override
    public void deletePattern(String name) {
        patterns.remove(name);
    }
}
