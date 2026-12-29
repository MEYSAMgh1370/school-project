package com.example.roshdeandishe.academic.shared;

public class ExtraClassException extends RuntimeException {
    private final ExtraClassError error;

    public ExtraClassException(ExtraClassError error) {
        super(error.toString());
        this.error = error;
    }

    public ExtraClassError error() {
        return error;
    }
}
