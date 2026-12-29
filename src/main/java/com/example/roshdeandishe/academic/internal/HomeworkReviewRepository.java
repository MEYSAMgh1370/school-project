package com.example.roshdeandishe.academic.internal;

import com.example.roshdeandishe.academic.HomeworkFacade.ReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface HomeworkReviewRepository extends JpaRepository<HomeworkReviewEntity, Long> {
    String HISTORY_FILTER = """
            from HomeworkReviewEntity review
            join HomeworkAssignmentEntity assignment on assignment.id = review.assignmentId
                and assignment.schoolId = review.schoolId
            join ClassEntity classroom on classroom.id = assignment.classId and classroom.schoolId = assignment.schoolId
            where review.schoolId = :schoolId and review.decidedAt <= :asOf
            and (:query = '' or assignment.authorId in :matchingUsers or review.reviewerId in :matchingUsers
                or locate(:query, trim(cast(function('regexp_replace',
                    function('translate', review.title, :normalizeFrom, :normalizeTo),
                    ' +', ' ', 'g') as String))) > 0
                or locate(:query, trim(cast(function('regexp_replace',
                    function('translate', classroom.name, :normalizeFrom, :normalizeTo),
                    ' +', ' ', 'g') as String))) > 0)
            """;

    @Query(value = "select 1 from (select pg_advisory_xact_lock(:namespace, :key)) as locked", nativeQuery = true)
    int lockDecisionHistory(int namespace, int key);

    Optional<HomeworkReviewEntity> findTopBySchoolIdAndAssignmentIdOrderByIdDesc(Long schoolId, Long assignmentId);

    @Query("""
            select review from HomeworkReviewEntity review
            where review.schoolId = :schoolId and review.assignmentId in :assignmentIds
              and review.id = (select max(candidate.id) from HomeworkReviewEntity candidate
                               where candidate.schoolId = :schoolId and candidate.assignmentId = review.assignmentId)
            """)
    List<HomeworkReviewEntity> findLatestBySchoolIdAndAssignmentIds(Long schoolId, Collection<Long> assignmentIds);

    List<HomeworkReviewEntity> findBySchoolIdAndAssignmentIdOrderByIdDesc(Long schoolId, Long assignmentId);

    long countBySchoolIdAndDecidedAtIsNull(Long schoolId);

    List<HomeworkReviewEntity> findBySchoolIdAndDecidedAtIsNullOrderBySubmittedAtAscIdAsc(Long schoolId);

    List<HomeworkReviewEntity> findBySchoolIdAndDecidedAtIsNotNullOrderByDecidedAtDescIdDesc(Long schoolId);

    @Query(value = """
            select review.id as id, review.title as title, classroom.name as className,
                assignment.authorId as authorId, review.dueAt as dueAt, review.decidedAt as decidedAt,
                review.status as status
            """ + HISTORY_FILTER + "order by review.decidedAt desc, review.id desc",
            countQuery = "select count(review.id) " + HISTORY_FILTER)
    Page<HistoryRow> findHistory(Long schoolId, Instant asOf, String query, Collection<Long> matchingUsers, String normalizeFrom,
                                 String normalizeTo, Pageable pageable);

    @Query(value = """
            select assignment.author_id from academic.homework_reviews review
            join academic.homework_assignments assignment
              on assignment.school_id = review.school_id and assignment.id = review.assignment_id
            where review.school_id = :schoolId and review.decided_at <= :asOf
            union
            select review.reviewer_id from academic.homework_reviews review
            where review.school_id = :schoolId and review.decided_at <= :asOf
            """, nativeQuery = true)
    List<Long> findHistoryActorIds(Long schoolId, Instant asOf);

    @Query("select review.assignmentId from HomeworkReviewEntity review where review.schoolId = :schoolId and review.id = :id")
    Optional<Long> findAssignmentId(Long schoolId, Long id);

    Optional<HomeworkReviewEntity> findBySchoolIdAndId(Long schoolId, Long id);

    interface HistoryRow {
        Long getId();
        String getTitle();
        String getClassName();
        Long getAuthorId();
        Instant getDueAt();
        Instant getDecidedAt();
        ReviewStatus getStatus();
    }
}
