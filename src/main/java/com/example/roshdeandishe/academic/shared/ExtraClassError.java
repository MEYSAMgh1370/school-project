package com.example.roshdeandishe.academic.shared;

public sealed interface ExtraClassError {
    record Invalid(String detail) implements ExtraClassError {}

    record NotFound() implements ExtraClassError {}

    record Overlap() implements ExtraClassError {}
}
