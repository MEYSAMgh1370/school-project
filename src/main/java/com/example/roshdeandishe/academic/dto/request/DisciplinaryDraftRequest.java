package com.example.roshdeandishe.academic.dto.request;

import java.time.LocalDate;

public record DisciplinaryDraftRequest(Long studentId, LocalDate incidentDate, String title, String details) {}
