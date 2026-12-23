package com.example.roshdeandishe.school.internal;

import com.example.roshdeandishe.school.SchoolFacade.SchoolStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

interface SchoolPortalRepository extends JpaRepository<SchoolPortalEntity, Long> {

    // The school row also exists before the first draft and serializes concurrent first writes.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select school from SchoolEntity school where school.id = :schoolId")
    Optional<SchoolEntity> lockSchool(Long schoolId);

    @Query("""
            select portal.published
            from SchoolPortalEntity portal, SchoolEntity school
            where school.id = portal.schoolId and portal.schoolId = :schoolId
              and school.status = :status and school.slug is not null and portal.publishedAt is not null
            """)
    Optional<SchoolPortalProfile> findPublishedProfile(Long schoolId, SchoolStatus status);
}
