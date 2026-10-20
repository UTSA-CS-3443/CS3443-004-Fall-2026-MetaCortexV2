package com.regez.core.grading;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import org.junit.jupiter.api.Test;

class StubGraderTest {

    @Test
    void returnsExpectedStubGrade() {
        Grader grader = new StubGrader();

        List<GradeTestCase> testCases = List.of(
                new GradeTestCase("hello", true), new GradeTestCase("123", false), new GradeTestCase("world", true));

        GradeResult result = grader.grade("hello", 0, testCases);

        assertEquals(3, result.totalTests());
        assertEquals(2, result.passedTests());
        assertFalse(result.passed());
    }

    @Test
    void handlesEmptyTestCases() {
        Grader grader = new StubGrader();

        GradeResult result = grader.grade("hello", 0, List.of());

        assertEquals(0, result.totalTests());
        assertEquals(0, result.passedTests());
    }
}
