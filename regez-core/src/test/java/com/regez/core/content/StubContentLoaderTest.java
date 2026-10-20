package com.regez.core.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class StubContentLoaderTest {

    @Test
    void loadsSampleLessons() {
        ContentLoader loader = new StubContentLoader();

        List<Lesson> lessons = loader.loadLessons();

        assertNotNull(lessons);
        assertEquals(3, lessons.size());
        assertFalse(lessons.get(0).title().isBlank());
    }

    @Test
    void loadsSampleReferenceTokens() {
        ContentLoader loader = new StubContentLoader();

        List<ReferenceToken> tokens = loader.loadReferenceTokens();

        assertNotNull(tokens);
        assertEquals(3, tokens.size());
        assertFalse(tokens.get(0).token().isBlank());
    }
}
