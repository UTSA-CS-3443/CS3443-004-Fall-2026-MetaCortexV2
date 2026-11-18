/* *************************************************
 *  Purpose: Tests that JsonContentLoader correctly
 *           parses bundled lesson and reference JSON
 *           files into domain objects.
 ************************************************* */
package com.regez.core.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.matching.MatchMode;
import java.util.List;
import org.junit.jupiter.api.Test;

class JsonContentLoaderTest {

    private final JsonContentLoader loader = new JsonContentLoader();

    @Test
    void loadsAllNineLessons() {
        List<Lesson> lessons = loader.loadLessons();

        assertEquals(9, lessons.size());
    }

    @Test
    void lessonsHaveExercises() {
        List<Lesson> lessons = loader.loadLessons();

        for (Lesson lesson : lessons) {
            assertFalse(lesson.exercises().isEmpty(), lesson.id() + " has no exercises");
        }
    }

    @Test
    void firstLessonParsedCorrectly() {
        Lesson first = loader.loadLessons().get(0);

        assertEquals("lesson-01", first.id());
        assertEquals("Literals", first.title());
        assertFalse(first.explanation().isBlank());
        assertEquals(2, first.exercises().size());

        Exercise ex = first.exercises().get(0);
        assertEquals("1.1", ex.id());
        assertEquals("Find a word", ex.title());
        assertEquals(MatchMode.FIND, ex.matchMode());
        assertEquals("cat", ex.solution());
        assertEquals(3, ex.shouldMatch().size());
        assertEquals(3, ex.shouldNotMatch().size());
    }

    @Test
    void fullMatchModeExerciseParsed() {
        List<Lesson> lessons = loader.loadLessons();
        Exercise fullMatch = lessons.stream()
                .flatMap(l -> l.exercises().stream())
                .filter(e -> e.matchMode() == MatchMode.FULL_MATCH)
                .findFirst()
                .orElse(null);

        assertNotNull(fullMatch, "At least one exercise should use full-match mode");
    }

    @Test
    void optionalHintAndSolutionNoteParsed() {
        Lesson first = loader.loadLessons().get(0);
        Exercise withHint = first.exercises().stream()
                .filter(e -> e.hint() != null)
                .findFirst()
                .orElse(null);

        assertNotNull(withHint, "At least one exercise in lesson 1 should have a hint");
    }

    @Test
    void loadsReferenceCategories() {
        List<ReferenceCategory> categories = loader.loadReferenceCategories();

        assertFalse(categories.isEmpty());
        assertTrue(categories.size() >= 5, "Expected at least 5 reference categories");

        for (ReferenceCategory cat : categories) {
            assertFalse(cat.category().isBlank());
            assertFalse(cat.tokens().isEmpty(), cat.category() + " has no tokens");
        }
    }

    @Test
    void referenceTokensHaveInsertFieldWhereExpected() {
        List<ReferenceCategory> categories = loader.loadReferenceCategories();
        ReferenceToken quantifier = categories.stream()
                .flatMap(c -> c.tokens().stream())
                .filter(t -> t.token().equals("{n}"))
                .findFirst()
                .orElse(null);

        assertNotNull(quantifier, "{n} token should exist in reference");
        assertEquals("{3}", quantifier.insert());
    }

    @Test
    void lessonsAreImmutable() {
        List<Lesson> lessons = loader.loadLessons();

        assertThrows(UnsupportedOperationException.class, () -> lessons.add(null));
    }
}
