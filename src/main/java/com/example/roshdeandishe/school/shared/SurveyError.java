package com.example.roshdeandishe.school.shared;

public sealed interface SurveyError {

    record InvalidInput(String field, String detail) implements SurveyError {}

    record NotFound() implements SurveyError {}

    record Closed() implements SurveyError {}

    record AlreadyVoted() implements SurveyError {}

    record AlreadyReported() implements SurveyError {}
}
