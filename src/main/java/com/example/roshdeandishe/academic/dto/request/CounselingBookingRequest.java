package com.example.roshdeandishe.academic.dto.request;

import java.time.Instant;

public record CounselingBookingRequest(Long studentId, Long counselorUserId, Instant startsAt, Instant endsAt) {}
