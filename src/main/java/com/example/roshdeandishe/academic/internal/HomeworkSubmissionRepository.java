package com.example.roshdeandishe.academic.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface HomeworkSubmissionRepository extends JpaRepository<HomeworkSubmissionEntity, Long> {
    List<HomeworkSubmissionEntity> findBySchoolIdAndAssignmentIdOrderBySubmittedAtAscIdAsc(Long schoolId, Long assignmentId);

    List<HomeworkSubmissionEntity> findBySchoolIdAndStudentIdAndAssignmentIdIn(
            Long schoolId, Long studentId, Collection<Long> assignmentIds);

    Optional<HomeworkSubmissionEntity> findBySchoolIdAndAssignmentIdAndStudentId(
            Long schoolId, Long assignmentId, Long studentId);

    Optional<HomeworkSubmissionEntity> findBySchoolIdAndAssignmentIdAndId(Long schoolId, Long assignmentId, Long id);
}
