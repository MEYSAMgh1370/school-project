package com.example.roshdeandishe.academic.dto.request;

import java.time.Instant;

public record CounselingScheduleRequest(Instant startsAt, Instant endsAt, Long expectedRevision) {}
