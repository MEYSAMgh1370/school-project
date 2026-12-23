package com.example.roshdeandishe.school.shared;

public sealed interface SchoolPortalError {

    record InvalidInput(String field, String detail) implements SchoolPortalError {
    }

    record RevisionChanged() implements SchoolPortalError {
    }

    record DraftRequired() implements SchoolPortalError {
    }

    record SlugRequired() implements SchoolPortalError {
    }

    record SchoolUnavailable() implements SchoolPortalError {
    }
}
