package com.example.roshdeandishe.school.shared;

public final class SurveyException extends RuntimeException {

    private final SurveyError error;

    public SurveyException(SurveyError error) {
        this.error = error;
    }

    public SurveyError error() {
        return error;
    }
}
