package com.example.roshdeandishe.academic.dto.request;

import java.time.Instant;

public record CreateHomeworkRequest(Long classId, String title, String instructions, Instant dueAt) {
}
