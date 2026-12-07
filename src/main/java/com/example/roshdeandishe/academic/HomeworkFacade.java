package com.example.roshdeandishe.academic;

import java.time.Instant;
import java.util.List;

public interface HomeworkFacade {

    List<TeachingClass> teachingClasses(Long schoolId, Long teacherId);

    List<Assignment> assignments(Long schoolId, Long teacherId);

    Assignment create(Long schoolId, Long teacherId, Long classId, String title, String instructions, Instant dueAt);

    Assignment publish(Long schoolId, Long teacherId, Long assignmentId);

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

    record Submission(Long id, String studentName, String answer, Instant submittedAt, long revision, String feedback,
                      Instant returnedAt) {
    }

    record StudentHomework(Assignment assignment, Submission submission) {
    }
}
