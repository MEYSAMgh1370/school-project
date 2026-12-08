package com.example.roshdeandishe.academic.controller;

import com.example.roshdeandishe.academic.HomeworkFacade;
import com.example.roshdeandishe.academic.HomeworkFacade.ReviewItem;
import com.example.roshdeandishe.academic.dto.request.DecideHomeworkReviewRequest;
import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.shared.RequiresModule;
import com.example.roshdeandishe.iam.shared.RequiresPermission;
import com.example.roshdeandishe.platform.TenantContext;
import org.springframework.web.bind.annotation.*;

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

    @PutMapping("/{reviewId}/decision")
    public ReviewItem decide(@PathVariable Long schoolId, @PathVariable Long reviewId,
                             @RequestBody DecideHomeworkReviewRequest request) {
        TenantContext.requireMatches(schoolId);
        return homework.decideReview(schoolId, iam.currentUserId().value(), reviewId, request.decision(), request.note());
    }
}
