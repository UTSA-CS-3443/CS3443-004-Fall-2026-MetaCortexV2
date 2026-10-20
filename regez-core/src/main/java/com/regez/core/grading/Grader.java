package com.regez.core.grading;

import java.util.List;

public interface Grader {

    GradeResult grade(String regex, int flags, List<GradeTestCase> testCases);
}
