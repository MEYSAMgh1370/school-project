package com.example.roshdeandishe.academic.controller;

import com.example.roshdeandishe.academic.HomeworkFacade;
import com.example.roshdeandishe.academic.HomeworkFacade.ReviewItem;
import com.example.roshdeandishe.academic.HomeworkFacade.Submission;
import com.example.roshdeandishe.academic.HomeworkFacade.TeacherAssignment;
import com.example.roshdeandishe.academic.HomeworkFacade.TeachingClass;
import com.example.roshdeandishe.academic.dto.request.CreateHomeworkRequest;
import com.example.roshdeandishe.academic.dto.request.ReturnHomeworkFeedbackRequest;
import com.example.roshdeandishe.academic.dto.request.SubmitHomeworkReviewRequest;
import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.shared.RequiresModule;
import com.example.roshdeandishe.iam.shared.RequiresPermission;
import com.example.roshdeandishe.platform.TenantContext;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/schools/{schoolId}/homework")
@RequiresModule("ACADEMIC")
@RequiresPermission("HOMEWORK_MANAGE")
public class HomeworkController {
    private final HomeworkFacade homework;
    private final IamFacade iam;

    public HomeworkController(HomeworkFacade homework, IamFacade iam) {
        this.homework = homework;
        this.iam = iam;
    }

    @GetMapping("/classes")
    public List<TeachingClass> classes(@PathVariable Long schoolId) {
        return homework.teachingClasses(schoolId, teacher(schoolId));
    }

    @GetMapping
    public List<TeacherAssignment> assignments(@PathVariable Long schoolId) {
        return homework.assignments(schoolId, teacher(schoolId));
    }

    @GetMapping("/publication-policy")
    public PublicationPolicy publicationPolicy(@PathVariable Long schoolId) {
        TenantContext.requireMatches(schoolId);
        return new PublicationPolicy(homework.isReviewRequired(schoolId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TeacherAssignment create(@PathVariable Long schoolId, @RequestBody CreateHomeworkRequest request) {
        return homework.create(schoolId, teacher(schoolId), request.classId(), request.title(), request.instructions(),
                request.dueAt());
    }

    @PutMapping("/{assignmentId}/publication")
    public TeacherAssignment publish(@PathVariable Long schoolId, @PathVariable Long assignmentId) {
        return homework.publish(schoolId, teacher(schoolId), assignmentId);
    }

    @PutMapping("/{assignmentId}/review")
    public TeacherAssignment submitForReview(@PathVariable Long schoolId, @PathVariable Long assignmentId,
                                             @RequestBody SubmitHomeworkReviewRequest request) {
        return homework.submitForReview(schoolId, teacher(schoolId), assignmentId, request.previousReviewId(),
                request.title(), request.instructions(), request.dueAt());
    }

    @GetMapping("/{assignmentId}/reviews")
    public List<ReviewItem> reviews(@PathVariable Long schoolId, @PathVariable Long assignmentId) {
        return homework.assignmentReviews(schoolId, teacher(schoolId), assignmentId);
    }

    @GetMapping("/{assignmentId}/submissions")
    public List<Submission> submissions(@PathVariable Long schoolId, @PathVariable Long assignmentId) {
        return homework.submissions(schoolId, teacher(schoolId), assignmentId);
    }

    @PutMapping("/{assignmentId}/submissions/{submissionId}/feedback")
    public Submission returnFeedback(@PathVariable Long schoolId, @PathVariable Long assignmentId,
                                     @PathVariable Long submissionId, @RequestBody ReturnHomeworkFeedbackRequest request) {
        return homework.returnFeedback(schoolId, teacher(schoolId), assignmentId, submissionId,
                request.expectedRevision(), request.feedback());
    }

    private Long teacher(Long schoolId) {
        TenantContext.requireMatches(schoolId);
        return iam.currentUserId().value();
    }

    public record PublicationPolicy(boolean required) {
    }
}
