package com.example.roshdeandishe.academic.internal;

import com.example.roshdeandishe.academic.AcademicFacade.StudentCounts;
import com.example.roshdeandishe.academic.StudentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface StudentRepository extends JpaRepository<StudentEntity, Long> {

    // برای idempotent بودن enrollStudent - یک کاربر نباید دوبار در همان
    // مدرسه به‌عنوان دانش‌آموز ثبت‌نام شود
    Optional<StudentEntity> findByUserIdAndSchoolId(Long userId, Long schoolId);

    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<StudentEntity> findLockedByUserIdAndSchoolId(Long userId, Long schoolId);

    @Query("""
            select count(s), count(distinct s.classId) from StudentEntity s
            where s.schoolId = :schoolId and s.status in :statuses
            """)
    StudentCounts counts(Long schoolId, Collection<StudentStatus> statuses);

    List<StudentEntity> findBySchoolId(Long schoolId);

    List<StudentEntity> findBySchoolIdAndIdIn(Long schoolId, Collection<Long> ids);

    List<StudentEntity> findBySchoolIdAndStatusIn(Long schoolId, Collection<StudentStatus> statuses);

    /**
     * دانش‌آموزِ ACTIVE/PENDING که هیچ ردیفِ ثبت‌نامی ندارد: «انتساب‌نشده». مدرسه‌ای که هیچ‌کدام ندارد و
     * سالِ جاری دارد «ردیاب‌شده» است (academic-year.md فاز ۳).
     */
    @Query("select count(s) from StudentEntity s where s.schoolId = :schoolId "
            + "and s.status in (com.example.roshdeandishe.academic.StudentStatus.ACTIVE, com.example.roshdeandishe.academic.StudentStatus.PENDING) "
            + "and not exists (select 1 from EnrollmentEntity e where e.studentId = s.id)")
    long countWithoutEnrollment(@org.springframework.data.repository.query.Param("schoolId") Long schoolId);

    @Query("select s from StudentEntity s where s.schoolId = :schoolId "
            + "and s.status in (com.example.roshdeandishe.academic.StudentStatus.ACTIVE, com.example.roshdeandishe.academic.StudentStatus.PENDING) "
            + "and not exists (select 1 from EnrollmentEntity e where e.studentId = s.id)")
    List<StudentEntity> findWithoutEnrollment(@org.springframework.data.repository.query.Param("schoolId") Long schoolId);
}
