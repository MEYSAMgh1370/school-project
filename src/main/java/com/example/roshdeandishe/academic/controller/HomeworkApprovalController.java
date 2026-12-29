package com.example.roshdeandishe.academic.controller;

import com.example.roshdeandishe.academic.HomeworkFacade;
import com.example.roshdeandishe.academic.HomeworkFacade.ReviewHistoryPage;
import com.example.roshdeandishe.academic.HomeworkFacade.ReviewItem;
import com.example.roshdeandishe.academic.dto.request.DecideHomeworkReviewRequest;
import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.shared.RequiresModule;
import com.example.roshdeandishe.iam.shared.RequiresPermission;
import com.example.roshdeandishe.platform.TenantContext;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/admin/schools/{schoolId}/homework-approvals")
@RequiresModule("ACADEMIC")
@RequiresPermission("APPROVAL_QUEUE_MANAGE")
public class HomeworkApprovalController {
    private final HomeworkFacade homework;
    private final IamFacade iam;

    public HomeworkApprovalController(HomeworkFacade homework, IamFacade iam) {
        this.homework = homework;
        this.iam = iam;
    }

    @GetMapping
    public List<ReviewItem> queue(@PathVariable Long schoolId, @RequestParam(defaultValue = "false") boolean history) {
        TenantContext.requireMatches(schoolId);
        return homework.reviewQueue(schoolId, history);
    }

    @GetMapping("/count")
    public long pendingCount(@PathVariable Long schoolId) {
        TenantContext.requireMatches(schoolId);
        return homework.pendingReviewCount(schoolId);
    }

    @GetMapping("/history")
    public ReviewHistoryPage history(@PathVariable Long schoolId, @RequestParam(defaultValue = "0") int page,
                                     @RequestParam(defaultValue = "25") int size,
                                     @RequestParam(name = "q", defaultValue = "") String query,
                                     @RequestParam(required = false) Instant asOf) {
        TenantContext.requireMatches(schoolId);
        return homework.reviewHistory(schoolId, page, size, query, asOf);
    }

    @GetMapping("/{reviewId}")
    public ReviewItem details(@PathVariable Long schoolId, @PathVariable Long reviewId) {
        TenantContext.requireMatches(schoolId);
        return homework.reviewDetails(schoolId, reviewId);
    }

    @PutMapping("/{reviewId}/decision")
    public ReviewItem decide(@PathVariable Long schoolId, @PathVariable Long reviewId,
                             @RequestBody DecideHomeworkReviewRequest request) {
        TenantContext.requireMatches(schoolId);
        return homework.decideReview(schoolId, iam.currentUserId().value(), reviewId, request.decision(), request.note());
    }
}
