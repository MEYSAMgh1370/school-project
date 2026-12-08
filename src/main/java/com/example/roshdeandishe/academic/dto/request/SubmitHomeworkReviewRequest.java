package com.example.roshdeandishe.academic.dto.request;

import java.time.Instant;

public record SubmitHomeworkReviewRequest(Long previousReviewId, String title, String instructions, Instant dueAt) {
}
