package com.example.roshdeandishe.academic.internal;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "homework_assignments", schema = "academic")
@Getter
@NoArgsConstructor
class HomeworkAssignmentEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long schoolId;

    @Column(nullable = false)
    private Long classId;

    @Column(nullable = false)
    private Long authorId;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 10000)
    private String instructions;

    @Column(nullable = false)
    private Instant dueAt;

    private Instant publishedAt;

    HomeworkAssignmentEntity(Long schoolId, Long classId, Long authorId, String title, String instructions, Instant dueAt) {
        this.schoolId = schoolId;
        this.classId = classId;
        this.authorId = authorId;
        revise(title, instructions, dueAt);
    }

    void revise(String title, String instructions, Instant dueAt) {
        this.title = title;
        this.instructions = instructions;
        this.dueAt = dueAt;
    }

    void publish(Instant now) {
        this.publishedAt = now;
    }
}
