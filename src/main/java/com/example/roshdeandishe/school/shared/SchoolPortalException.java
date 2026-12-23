package com.example.roshdeandishe.school.shared;

public final class SchoolPortalException extends RuntimeException {
    private final SchoolPortalError error;

    public SchoolPortalException(SchoolPortalError error) {
        this.error = error;
    }

    public SchoolPortalError error() {
        return error;
    }
}
