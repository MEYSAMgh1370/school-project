package com.example.roshdeandishe.academic.internal;

import com.example.roshdeandishe.academic.HomeworkFacade.ReviewStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "homework_reviews", schema = "academic")
@Getter
@NoArgsConstructor
class HomeworkReviewEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long schoolId;

    @Column(nullable = false)
    private Long assignmentId;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 10000)
    private String instructions;

    @Column(nullable = false)
    private Instant dueAt;

    @Column(nullable = false)
    private Instant submittedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReviewStatus status;

    private Long reviewerId;

    private Instant decidedAt;

    @Column(length = 2000)
    private String note;

    HomeworkReviewEntity(HomeworkAssignmentEntity assignment, Instant submittedAt) {
        this.schoolId = assignment.getSchoolId();
        this.assignmentId = assignment.getId();
        this.title = assignment.getTitle();
        this.instructions = assignment.getInstructions();
        this.dueAt = assignment.getDueAt();
        this.submittedAt = submittedAt;
        this.status = ReviewStatus.PENDING;
    }

    void decide(ReviewStatus status, Long reviewerId, Instant decidedAt, String note) {
        this.status = status;
        this.reviewerId = reviewerId;
        this.decidedAt = decidedAt;
        this.note = note;
    }
}
