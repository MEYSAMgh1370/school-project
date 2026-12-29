package com.example.roshdeandishe.exam.internal;

import com.example.roshdeandishe.exam.ExamType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

interface ExamRepository extends JpaRepository<ExamEntity, Long> {

    @Query("""
            select count(e) from ExamEntity e where e.schoolId = :schoolId
            and e.examType = :type and :now between e.startAt and e.endAt
            """)
    long countActive(Long schoolId, ExamType type, LocalDateTime now);

    List<ExamEntity> findBySchoolIdAndExamTypeOrderByIdDesc(Long schoolId, ExamType examType);

    Optional<ExamEntity> findByStudentIdAndExamTypeAndWeekStart(Long studentId, ExamType examType, LocalDate weekStart);

    List<ExamEntity> findByStudentIdAndExamTypeOrderByWeekStartDesc(Long studentId, ExamType examType);

    @Query("""
            select e from ExamEntity e where e.schoolId = :schoolId
              and e.endAt >= :now and e.endAt < :before
              and ((e.examType = :weekly and e.studentId = :studentId)
                or (e.examType = :collective and exists (
                    select a.id from ExamAssignmentEntity a where a.examId = e.id and a.studentId = :studentId)))
            """)
    List<ExamEntity> findClosingForStudent(Long schoolId, Long studentId, LocalDateTime now,
                                          LocalDateTime before, ExamType weekly, ExamType collective);
}
