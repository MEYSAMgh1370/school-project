package com.example.roshdeandishe.transportation.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

public record CorrectCheckInRequest(Integer expectedRevision, @JsonProperty(required = true) Instant occurredAt,
                                    String reason) {}
