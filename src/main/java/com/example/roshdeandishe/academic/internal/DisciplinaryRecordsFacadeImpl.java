package com.example.roshdeandishe.academic.internal;

import com.example.roshdeandishe.academic.DisciplinaryRecordsFacade;
import com.example.roshdeandishe.academic.shared.AcademicError;
import com.example.roshdeandishe.academic.shared.AcademicException;
import com.example.roshdeandishe.iam.AccessContext;
import com.example.roshdeandishe.iam.AccessDecision;
import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.IamFacade.UserId;
import com.example.roshdeandishe.iam.shared.exception.IamError;
import com.example.roshdeandishe.iam.shared.exception.IamException;
import com.example.roshdeandishe.school.SchoolFacade;
import com.example.roshdeandishe.school.SchoolFacade.SchoolStatus;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
class DisciplinaryRecordsFacadeImpl implements DisciplinaryRecordsFacade {
    private static final Limit PAGE_SIZE = Limit.of(20);

    private final DisciplinaryRecordRepository records;
    private final DisciplinaryRevisionRepository revisions;
    private final StudentRepository students;
    private final StudentGuardianRepository guardians;
    private final IamFacade iam;
    private final SchoolFacade schools;

    DisciplinaryRecordsFacadeImpl(DisciplinaryRecordRepository records, DisciplinaryRevisionRepository revisions,
                                 StudentRepository students, StudentGuardianRepository guardians,
                                 IamFacade iam, SchoolFacade schools) {
        this.records = records;
        this.revisions = revisions;
        this.students = students;
        this.guardians = guardians;
        this.iam = iam;
        this.schools = schools;
    }

    @Override
    @Transactional(readOnly = true)
    public List<StaffRecord> list(Long schoolId, Long studentId, Long beforeId) {
        activeActor(schoolId);
        long cursor = cursor(beforeId);
        if (studentId == null) {
            return records.findBySchoolIdAndIdLessThanOrderByIdDesc(schoolId, cursor, PAGE_SIZE).stream()
                    .map(DisciplinaryRecordsFacadeImpl::staffView).toList();
        }
        return records.findBySchoolIdAndStudentIdAndIdLessThanOrderByIdDesc(schoolId, studentId, cursor, PAGE_SIZE)
                .stream().map(DisciplinaryRecordsFacadeImpl::staffView).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StudentChoice> staffStudents(Long schoolId) {
        activeActor(schoolId);
        return studentChoices(students.findBySchoolId(schoolId));
    }

    @Override
    @Transactional
    public StaffRecord create(Long schoolId, Long studentId, Incident incident) {
        UserId actor = activeActor(schoolId);
        if (studentId == null || studentId <= 0) {
            throw invalid("دانش‌آموز را انتخاب کنید.");
        }
        students.findById(studentId).filter(student -> student.getSchoolId().equals(schoolId))
                .orElseThrow(() -> new AcademicException(new AcademicError.StudentNotFound(studentId)));
        var record = records.save(new DisciplinaryRecordEntity(schoolId, studentId, normalize(incident)));
        saveRevision(record, Action.CREATED, actor, now(), null);
        return staffView(record);
    }

    @Override
    @Transactional
    public StaffRecord finalizeRecord(Long schoolId, Long recordId, Long expectedRevision) {
        UserId actor = activeActor(schoolId);
        var record = lockRevision(schoolId, recordId, expectedRevision);
        if (record.getFinalizedAt() == null) {
            Instant finalizedAt = now();
            record.finalizeAt(finalizedAt);
            saveRevision(record, Action.FINALIZED, actor, finalizedAt, null);
        }
        return staffView(record);
    }

    @Override
    @Transactional
    public StaffRecord correct(Long schoolId, Long recordId, Long expectedRevision, Incident incident, String reason) {
        UserId actor = activeActor(schoolId);
        var record = lockRevision(schoolId, recordId, expectedRevision);
        String correctionReason = requiredText(reason, 1000, "دلیل اصلاح را با حداکثر ۱۰۰۰ نویسه وارد کنید.");
        record.correct(normalize(incident));
        saveRevision(record, Action.CORRECTED, actor, now(), correctionReason);
        return staffView(record);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Revision> revisions(Long schoolId, Long recordId, Long beforeRevision) {
        activeActor(schoolId);
        if (!records.existsBySchoolIdAndId(schoolId, recordId)) {
            throw notFound();
        }
        var history = revisions.findBySchoolIdAndRecordIdAndRevisionLessThanOrderByRevisionDesc(
                schoolId, recordId, cursor(beforeRevision), PAGE_SIZE);
        Map<Long, String> actorNames = iam.findUserNames(history.stream()
                .map(DisciplinaryRevisionEntity::getActorUserId).distinct().toList());
        return history.stream()
                .map(revision -> new Revision(revision.getRevision(), revision.getIncidentDate(), revision.getTitle(),
                        revision.getDetails(), revision.getFinalizedAt(), revision.getAction(), revision.getActorUserId(),
                        revision.getRecordedAt(), revision.getReason(), actorNames.get(revision.getActorUserId())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FamilyRecord> finalizedForFamily(Long schoolId, Long studentId, Long beforeId) {
        UserId user = activeActor(schoolId);
        Set<Long> studentIds = visibleStudents(schoolId, user);
        if (studentId != null) {
            if (!studentIds.contains(studentId)) {
                throw notFound();
            }
            studentIds = Set.of(studentId);
        }
        requireFamilyEntitlement(schoolId, user);
        long cursor = cursor(beforeId);
        if (studentIds.isEmpty()) {
            return List.of();
        }
        return records.findBySchoolIdAndStudentIdInAndFinalizedAtIsNotNullAndIdLessThanOrderByIdDesc(
                        schoolId, studentIds, cursor, PAGE_SIZE).stream()
                .map(record -> new FamilyRecord(record.getId(), record.getStudentId(), record.getIncidentDate(),
                        record.getTitle(), record.getDetails(), record.getFinalizedAt()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StudentChoice> familyStudents(Long schoolId) {
        UserId user = activeActor(schoolId);
        Set<Long> studentIds = visibleStudents(schoolId, user);
        requireFamilyEntitlement(schoolId, user);
        return studentIds.isEmpty() ? List.of() : studentChoices(students.findBySchoolIdAndIdIn(schoolId, studentIds));
    }

    private List<StudentChoice> studentChoices(List<StudentEntity> eligibleStudents) {
        Map<Long, String> names = iam.findUserNames(eligibleStudents.stream().map(StudentEntity::getUserId).toList());
        return eligibleStudents.stream()
                .map(student -> new StudentChoice(student.getId(), names.getOrDefault(student.getUserId(), "دانش‌آموز")))
                .sorted(Comparator.comparing(StudentChoice::name).thenComparing(StudentChoice::id))
                .toList();
    }

    private void requireFamilyEntitlement(Long schoolId, UserId user) {
        // /api/me routes resolve the school from the path without running the tenant filter.
        var access = iam.checkAccess(user, new IamFacade.ModuleCode("ACADEMIC"), new AccessContext.SchoolContext(schoolId));
        if (access instanceof AccessDecision.Denied denied) {
            throw new IamException(new IamError.ModuleNotEntitled("ACADEMIC", schoolId, denied.reason()));
        }
    }

    private Set<Long> visibleStudents(Long schoolId, UserId user) {
        Set<String> roles = iam.findActiveRoleCodes(user, schoolId);
        if (!roles.contains("STUDENT") && !roles.contains("PARENT")) {
            throw notFound();
        }
        Set<Long> studentIds = new HashSet<>();
        if (roles.contains("STUDENT")) {
            students.findByUserIdAndSchoolId(user.value(), schoolId)
                    .ifPresent(student -> studentIds.add(student.getId()));
        }
        if (roles.contains("PARENT")) {
            guardians.findByGuardianUserIdAndSchoolId(user.value(), schoolId)
                    .forEach(link -> studentIds.add(link.getStudentId()));
        }
        return studentIds;
    }

    private UserId activeActor(Long schoolId) {
        UserId user = iam.currentUserId();
        if (!iam.isUserActive(user) || schools.findSchool(new SchoolFacade.SchoolId(schoolId))
                .filter(school -> school.status() == SchoolStatus.ACTIVE).isEmpty()) {
            throw notFound();
        }
        return user;
    }

    private DisciplinaryRecordEntity lockRevision(Long schoolId, Long recordId, Long expectedRevision) {
        if (expectedRevision == null || expectedRevision <= 0) {
            throw invalid("نسخهٔ مورد بررسی را مشخص کنید.");
        }
        var record = records.findLockedBySchoolIdAndId(schoolId, recordId)
                .orElseThrow(DisciplinaryRecordsFacadeImpl::notFound);
        if (record.getRevision() != expectedRevision) {
            throw new AcademicException(new AcademicError.DisciplinaryRecordChanged());
        }
        return record;
    }

    private void saveRevision(DisciplinaryRecordEntity record, Action action, UserId actor, Instant now, String reason) {
        revisions.save(new DisciplinaryRevisionEntity(record, action, actor.value(), now, reason));
    }

    private static StaffRecord staffView(DisciplinaryRecordEntity record) {
        return new StaffRecord(record.getId(), record.getStudentId(), record.getIncidentDate(), record.getTitle(),
                record.getDetails(), record.getRevision(), record.getFinalizedAt());
    }

    private static Incident normalize(Incident incident) {
        LocalDate date = incident.incidentDate();
        if (date == null || date.getYear() < 1 || date.getYear() > 9999) {
            throw invalid("تاریخ رویداد را وارد کنید.");
        }
        return new Incident(date,
                requiredText(incident.title(), 160, "عنوان را با حداکثر ۱۶۰ نویسه وارد کنید."),
                requiredText(incident.details(), 4000, "شرح را با حداکثر ۴۰۰۰ نویسه وارد کنید."));
    }

    private static String requiredText(String value, int maxLength, String message) {
        if (value == null) {
            throw invalid(message);
        }
        String text = value.strip();
        if (text.isEmpty() || text.length() > maxLength || text.indexOf('\0') >= 0) {
            throw invalid(message);
        }
        return text;
    }

    private static long cursor(Long before) {
        if (before == null) {
            return Long.MAX_VALUE;
        }
        if (before <= 0) {
            throw invalid("نشانگر صفحه باید مثبت باشد.");
        }
        return before;
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private static AcademicException notFound() {
        return new AcademicException(new AcademicError.DisciplinaryRecordNotFound());
    }

    private static AcademicException invalid(String reason) {
        return new AcademicException(new AcademicError.InvalidDisciplinaryRecord(reason));
    }
}
