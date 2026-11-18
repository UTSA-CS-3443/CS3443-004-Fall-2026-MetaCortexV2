/* *************************************************
 *  Purpose: Tests compact constructor validation
 *           on content domain records.
 ************************************************* */
package com.regez.core.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.regez.core.matching.MatchMode;
import java.util.List;
import org.junit.jupiter.api.Test;

class ContentRecordValidationTest {

    private static final List<TestString> MATCH = List.of(new TestString("a", "msg"));
    private static final List<TestString> NO_MATCH = List.of(new TestString("b", "msg"));

    @Test
    void testStringRejectsNullString() {
        assertThrows(IllegalArgumentException.class, () -> new TestString(null, "msg"));
    }

    @Test
    void testStringRejectsNullMessage() {
        assertThrows(IllegalArgumentException.class, () -> new TestString("a", null));
    }

    @Test
    void exerciseRejectsNullId() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new Exercise(null, "t", "p", MatchMode.FIND, MATCH, NO_MATCH, null, "s", null));
    }

    @Test
    void exerciseRejectsBlankTitle() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new Exercise("1.1", " ", "p", MatchMode.FIND, MATCH, NO_MATCH, null, "s", null));
    }

    @Test
    void exerciseRejectsNullMatchMode() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new Exercise("1.1", "t", "p", null, MATCH, NO_MATCH, null, "s", null));
    }

    @Test
    void exerciseRejectsEmptyShouldMatch() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new Exercise("1.1", "t", "p", MatchMode.FIND, List.of(), NO_MATCH, null, "s", null));
    }

    @Test
    void exerciseRejectsBlankSolution() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new Exercise("1.1", "t", "p", MatchMode.FIND, MATCH, NO_MATCH, null, "", null));
    }

    @Test
    void lessonRejectsNullId() {
        Exercise ex = new Exercise("1.1", "t", "p", MatchMode.FIND, MATCH, NO_MATCH, null, "s", null);
        assertThrows(IllegalArgumentException.class, () -> new Lesson(null, "t", "e", List.of(ex)));
    }

    @Test
    void lessonRejectsEmptyExercises() {
        assertThrows(IllegalArgumentException.class, () -> new Lesson("l-01", "t", "e", List.of()));
    }

    @Test
    void referenceCategoryRejectsBlankName() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new ReferenceCategory("", List.of(new ReferenceToken("\\d", "digit"))));
    }

    @Test
    void referenceCategoryRejectsEmptyTokens() {
        assertThrows(IllegalArgumentException.class, () -> new ReferenceCategory("Cat", List.of()));
    }

    @Test
    void referenceTokenRejectsNullToken() {
        assertThrows(IllegalArgumentException.class, () -> new ReferenceToken(null, "meaning"));
    }

    @Test
    void referenceTokenRejectsBlankMeaning() {
        assertThrows(IllegalArgumentException.class, () -> new ReferenceToken("\\d", " "));
    }

    @Test
    void referenceTokenTwoArgConstructorSetsInsertNull() {
        ReferenceToken token = new ReferenceToken("\\d", "digit");
        assertEquals("\\d", token.token());
        assertEquals("digit", token.meaning());
        assertNull(token.insert());
    }
}
