package com.example.roshdeandishe.academic.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface HomeworkReviewRepository extends JpaRepository<HomeworkReviewEntity, Long> {
    Optional<HomeworkReviewEntity> findTopBySchoolIdAndAssignmentIdOrderByIdDesc(Long schoolId, Long assignmentId);

    @Query("""
            select review from HomeworkReviewEntity review
            where review.schoolId = :schoolId and review.assignmentId in :assignmentIds
              and review.id = (select max(candidate.id) from HomeworkReviewEntity candidate
                               where candidate.schoolId = :schoolId and candidate.assignmentId = review.assignmentId)
            """)
    List<HomeworkReviewEntity> findLatestBySchoolIdAndAssignmentIds(Long schoolId, Collection<Long> assignmentIds);

    List<HomeworkReviewEntity> findBySchoolIdAndAssignmentIdOrderByIdDesc(Long schoolId, Long assignmentId);

    List<HomeworkReviewEntity> findBySchoolIdAndDecidedAtIsNullOrderBySubmittedAtAscIdAsc(Long schoolId);

    List<HomeworkReviewEntity> findBySchoolIdAndDecidedAtIsNotNullOrderByDecidedAtDescIdDesc(Long schoolId);

    @Query("select review.assignmentId from HomeworkReviewEntity review where review.schoolId = :schoolId and review.id = :id")
    Optional<Long> findAssignmentId(Long schoolId, Long id);

    Optional<HomeworkReviewEntity> findBySchoolIdAndId(Long schoolId, Long id);
}
