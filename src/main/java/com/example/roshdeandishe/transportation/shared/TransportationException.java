package com.example.roshdeandishe.transportation.shared;

public final class TransportationException extends RuntimeException {
    private final TransportationError error;

    public TransportationException(TransportationError error) {
        this.error = error;
    }

    public TransportationError error() {
        return error;
    }
}
