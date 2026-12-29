package com.example.roshdeandishe.academic.shared;

public sealed interface CounselingError {
    record Invalid(String detail) implements CounselingError {}
    record NotFound() implements CounselingError {}
    record Overlap() implements CounselingError {}
    record Canceled() implements CounselingError {}
    record Stale() implements CounselingError {}
}
