package com.example.roshdeandishe.academic.internal;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface HomeworkAssignmentRepository extends JpaRepository<HomeworkAssignmentEntity, Long> {
    List<HomeworkAssignmentEntity> findBySchoolIdAndAuthorIdAndClassIdInOrderByDueAtAscIdDesc(
            Long schoolId, Long authorId, Collection<Long> classIds);

    List<HomeworkAssignmentEntity> findBySchoolIdAndClassIdAndPublishedAtIsNotNullOrderByDueAtAscIdDesc(
            Long schoolId, Long classId);

    Optional<HomeworkAssignmentEntity> findBySchoolIdAndIdAndAuthorId(Long schoolId, Long id, Long authorId);

    Optional<HomeworkAssignmentEntity> findBySchoolIdAndId(Long schoolId, Long id);

    List<HomeworkAssignmentEntity> findBySchoolIdAndIdIn(Long schoolId, Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<HomeworkAssignmentEntity> findLockedBySchoolIdAndId(Long schoolId, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<HomeworkAssignmentEntity> findLockedBySchoolIdAndIdAndAuthorId(Long schoolId, Long id, Long authorId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<HomeworkAssignmentEntity> findLockedBySchoolIdAndIdAndClassIdAndPublishedAtIsNotNull(
            Long schoolId, Long id, Long classId);
}
