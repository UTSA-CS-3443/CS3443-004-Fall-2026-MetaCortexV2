/* *************************************************
 *  Purpose: Tests compact constructor validation
 *           on content domain records.
 ************************************************* */
package com.regez.core.model.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.model.grading.GradeTestCase;
import com.regez.core.model.matching.MatchMode;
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
    void testStringRejectsBlankMessage() {
        assertThrows(IllegalArgumentException.class, () -> new TestString("a", "  "));
    }

    @Test
    void testStringAcceptsEmptyString() {
        assertEquals("", new TestString("", "msg").string());
    }

    @Test
    void exerciseRejectsBlankHint() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new Exercise("1.1", "t", "p", MatchMode.FIND, MATCH, NO_MATCH, " ", "s", null));
    }

    @Test
    void exerciseRejectsEmptySolutionNote() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new Exercise("1.1", "t", "p", MatchMode.FIND, MATCH, NO_MATCH, null, "s", ""));
    }

    @Test
    void referenceTokenRejectsBlankInsert() {
        assertThrows(IllegalArgumentException.class, () -> new ReferenceToken("\\d", "a digit", ""));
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
    void toGradeTestCasesListsShouldMatchThenShouldNotMatch() {
        Exercise ex = new Exercise(
                "1.1",
                "t",
                "p",
                MatchMode.FIND,
                List.of(new TestString("a1", "m1"), new TestString("a2", "m2")),
                List.of(new TestString("b1", "m3")),
                null,
                "s",
                null);

        List<GradeTestCase> testCases = ex.toGradeTestCases();

        assertEquals(
                List.of(
                        new GradeTestCase("a1", true, "m1"),
                        new GradeTestCase("a2", true, "m2"),
                        new GradeTestCase("b1", false, "m3")),
                testCases);
    }

    @Test
    void toGradeTestCasesMarksExpectedMatchByList() {
        Exercise ex = new Exercise("1.1", "t", "p", MatchMode.FIND, MATCH, NO_MATCH, null, "s", null);

        List<GradeTestCase> testCases = ex.toGradeTestCases();

        assertTrue(testCases.get(0).expectedMatch());
        assertFalse(testCases.get(1).expectedMatch());
    }

    @Test
    void toGradeTestCasesReturnsUnmodifiableList() {
        Exercise ex = new Exercise("1.1", "t", "p", MatchMode.FIND, MATCH, NO_MATCH, null, "s", null);

        assertThrows(
                UnsupportedOperationException.class, () -> ex.toGradeTestCases().add(new GradeTestCase("x", true)));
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
