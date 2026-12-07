package com.example.roshdeandishe.academic.internal;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "homework_submissions", schema = "academic")
@Getter
@NoArgsConstructor
class HomeworkSubmissionEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long schoolId;

    @Column(nullable = false)
    private Long assignmentId;

    @Column(nullable = false)
    private Long studentId;

    @Column(nullable = false, length = 10000)
    private String answer;

    @Column(nullable = false)
    private Instant submittedAt;

    @Column(nullable = false)
    private long revision;

    @Column(length = 10000)
    private String feedback;

    private Instant returnedAt;

    HomeworkSubmissionEntity(Long schoolId, Long assignmentId, Long studentId, String answer, Instant now) {
        this.schoolId = schoolId;
        this.assignmentId = assignmentId;
        this.studentId = studentId;
        submit(answer, now);
    }

    void submit(String answer, Instant now) {
        this.answer = answer;
        this.submittedAt = now;
        this.revision++;
    }

    void returnFeedback(String feedback, Instant now) {
        this.feedback = feedback;
        this.returnedAt = now;
    }
}
