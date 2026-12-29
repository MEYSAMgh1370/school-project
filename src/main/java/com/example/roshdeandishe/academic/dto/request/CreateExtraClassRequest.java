package com.example.roshdeandishe.academic.dto.request;

import java.time.Instant;

public record CreateExtraClassRequest(String title, Long classId, Long teacherUserId, Instant startsAt, Instant endsAt) {}
