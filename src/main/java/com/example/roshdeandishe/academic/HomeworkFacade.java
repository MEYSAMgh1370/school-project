package com.example.roshdeandishe.academic;

import java.time.Instant;
import java.util.List;

public interface HomeworkFacade {

    List<TeachingClass> teachingClasses(Long schoolId, Long teacherId);

    List<TeacherAssignment> assignments(Long schoolId, Long teacherId);

    TeacherAssignment create(Long schoolId, Long teacherId, Long classId, String title, String instructions, Instant dueAt);

    TeacherAssignment publish(Long schoolId, Long teacherId, Long assignmentId);

    boolean isReviewRequired(Long schoolId);

    TeacherAssignment submitForReview(Long schoolId, Long teacherId, Long assignmentId, Long previousReviewId,
                                      String title, String instructions, Instant dueAt);

    List<ReviewItem> assignmentReviews(Long schoolId, Long teacherId, Long assignmentId);

    long pendingReviewCount(Long schoolId);

    List<ReviewItem> reviewQueue(Long schoolId, boolean history);

    ReviewHistoryPage reviewHistory(Long schoolId, int page, int size, String query, Instant asOf);

    ReviewItem reviewDetails(Long schoolId, Long reviewId);

    ReviewItem decideReview(Long schoolId, Long reviewerId, Long reviewId, ReviewStatus decision, String note);

    List<Submission> submissions(Long schoolId, Long teacherId, Long assignmentId);

    Submission returnFeedback(Long schoolId, Long teacherId, Long assignmentId, Long submissionId,
                              Long expectedRevision, String feedback);

    List<StudentHomework> studentHomework(Long schoolId, Long userId);

    Submission submit(Long schoolId, Long userId, Long assignmentId, String answer);

    record TeachingClass(Long id, String name) {
    }

    record Assignment(Long id, Long classId, String className, String title, String instructions,
                      Instant dueAt, Instant publishedAt) {
    }

    record TeacherAssignment(Long id, Long classId, String className, String title, String instructions,
                             Instant dueAt, Instant publishedAt, ReviewStatus reviewStatus, Long reviewId) {
    }

    enum ReviewStatus {
        PENDING, APPROVED, CHANGES_REQUESTED, REJECTED
    }

    record ReviewItem(Long id, Long assignmentId, String title, String instructions, String className,
                      String authorName, Instant dueAt, Instant submittedAt, ReviewStatus status,
                      String reviewerName, Instant decidedAt, String note) {
    }

    record ReviewSummary(Long id, String title, String className, String authorName, Instant dueAt,
                         Instant decidedAt, ReviewStatus status) {
    }

    record ReviewHistoryPage(List<ReviewSummary> items, int page, int totalPages, Instant asOf) {
    }

    record Submission(Long id, String studentName, String answer, Instant submittedAt, long revision, String feedback,
                      Instant returnedAt) {
    }

    record StudentHomework(Assignment assignment, Submission submission) {
    }
}
