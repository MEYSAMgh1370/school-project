package com.example.roshdeandishe.academic.dto.request;

import com.example.roshdeandishe.academic.HomeworkFacade.ReviewStatus;

public record DecideHomeworkReviewRequest(ReviewStatus decision, String note) {
}
