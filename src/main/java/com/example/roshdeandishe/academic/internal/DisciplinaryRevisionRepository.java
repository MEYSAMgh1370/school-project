package com.example.roshdeandishe.academic.internal;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface DisciplinaryRevisionRepository extends JpaRepository<DisciplinaryRevisionEntity, Long> {
    List<DisciplinaryRevisionEntity> findBySchoolIdAndRecordIdAndRevisionLessThanOrderByRevisionDesc(
            Long schoolId, Long recordId, long beforeRevision, Limit limit);
}
