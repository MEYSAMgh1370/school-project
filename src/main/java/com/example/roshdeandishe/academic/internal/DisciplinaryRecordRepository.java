package com.example.roshdeandishe.academic.internal;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface DisciplinaryRecordRepository extends JpaRepository<DisciplinaryRecordEntity, Long> {
    boolean existsBySchoolIdAndId(Long schoolId, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<DisciplinaryRecordEntity> findLockedBySchoolIdAndId(Long schoolId, Long id);

    List<DisciplinaryRecordEntity> findBySchoolIdAndIdLessThanOrderByIdDesc(
            Long schoolId, long beforeId, Limit limit);

    List<DisciplinaryRecordEntity> findBySchoolIdAndStudentIdAndIdLessThanOrderByIdDesc(
            Long schoolId, Long studentId, long beforeId, Limit limit);

    List<DisciplinaryRecordEntity> findBySchoolIdAndStudentIdInAndFinalizedAtIsNotNullAndIdLessThanOrderByIdDesc(
            Long schoolId, Collection<Long> studentIds, long beforeId, Limit limit);
}
