package com.regez.core.grading;

import java.util.List;

public class StubGrader implements Grader {

    @Override
    public GradeResult grade(String regex, int flags, List<GradeTestCase> testCases) {

        int total = testCases.size();

        // Temporary sample result for the Tutorial screen.
        int passed = total == 0 ? 0 : total - 1;

        return new GradeResult(total, passed, total == passed);
    }
}
