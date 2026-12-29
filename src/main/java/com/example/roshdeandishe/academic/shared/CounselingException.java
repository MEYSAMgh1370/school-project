package com.example.roshdeandishe.academic.shared;

public class CounselingException extends RuntimeException {
    private final CounselingError error;

    public CounselingException(CounselingError error) {
        this.error = error;
    }

    public CounselingError error() {
        return error;
    }
}
