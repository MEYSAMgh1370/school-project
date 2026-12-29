package com.example.roshdeandishe.transportation.shared;

public sealed interface TransportationError {
    record Invalid(String detail) implements TransportationError {}
    record NotFound() implements TransportationError {}
    record AlreadyRecorded() implements TransportationError {}
    record Stale() implements TransportationError {}
}
