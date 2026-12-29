package com.example.roshdeandishe.academic.dto.request;

import java.time.LocalDate;

public record DisciplinaryCorrectionRequest(Long expectedRevision, LocalDate incidentDate, String title,
                                            String details, String reason) {}
