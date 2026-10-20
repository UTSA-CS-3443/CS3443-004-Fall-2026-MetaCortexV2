package com.regez.core.grading;

public record GradeResult(int totalTests, int passedTests) {

    public boolean passed() {
        return passedTests == totalTests;
    }
}
