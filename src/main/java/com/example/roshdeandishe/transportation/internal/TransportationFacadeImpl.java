package com.example.roshdeandishe.transportation.internal;

import com.example.roshdeandishe.academic.AcademicFacade;
import com.example.roshdeandishe.academic.AcademicFacade.StudentInfo;
import com.example.roshdeandishe.iam.AccessContext;
import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.IamFacade.ModuleCode;
import com.example.roshdeandishe.iam.IamFacade.UserId;
import com.example.roshdeandishe.school.SchoolFacade;
import com.example.roshdeandishe.school.SchoolFacade.SchoolId;
import com.example.roshdeandishe.school.SchoolFacade.SchoolInfo;
import com.example.roshdeandishe.transportation.TransportationFacade;
import com.example.roshdeandishe.transportation.shared.TransportationError;
import com.example.roshdeandishe.transportation.shared.TransportationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
class TransportationFacadeImpl implements TransportationFacade {
    private static final int PAGE_SIZE = 20;
    private static final int MAX_REASON_LENGTH = 500;
    private static final ModuleCode MODULE = new ModuleCode("TRANSPORTATION");

    private final TransportCheckInRepository checkIns;
    private final AcademicFacade academic;
    private final IamFacade iam;
    private final SchoolFacade schools;

    TransportationFacadeImpl(TransportCheckInRepository checkIns, AcademicFacade academic, IamFacade iam,
                             SchoolFacade schools) {
        this.checkIns = checkIns;
        this.academic = academic;
        this.iam = iam;
        this.schools = schools;
    }

    @Override
    public Choices choices(long schoolId) {
        String timeZone = schoolZone(schoolId).getId();
        List<StudentInfo> roster = academic.listStudents(schoolId);
        Map<Long, String> names = iam.findUserNames(roster.stream().map(StudentInfo::userId)
                .filter(Objects::nonNull).distinct().toList());
        List<StudentChoice> students = roster.stream()
                .map(student -> new StudentChoice(student.id().value(),
                        student.userId() == null ? "دانش‌آموز" : names.getOrDefault(student.userId(), "دانش‌آموز")))
                .sorted(Comparator.comparing(StudentChoice::name).thenComparingLong(StudentChoice::id))
                .toList();
        return new Choices(timeZone, students);
    }

    @Override
    public Page list(long schoolId, LocalDate tripDate, int page) {
        if (page < 0) {
            throw invalid("شمارهٔ صفحه نباید منفی باشد.");
        }
        List<CheckIn> rows = checkIns.list(schoolId, tripDate, (long) page * PAGE_SIZE, PAGE_SIZE + 1);
        boolean hasNext = rows.size() > PAGE_SIZE;
        return new Page(hasNext ? List.copyOf(rows.subList(0, PAGE_SIZE)) : rows, page, hasNext);
    }

    @Override
    public CheckIn get(long schoolId, CheckInKey key) {
        return checkIns.latest(schoolId, key).orElseThrow(TransportationFacadeImpl::notFound);
    }

    @Override
    public List<CheckIn> history(long schoolId, CheckInKey key) {
        List<CheckIn> revisions = checkIns.history(schoolId, key);
        if (revisions.isEmpty()) {
            throw notFound();
        }
        return revisions;
    }

    @Override
    @Transactional
    public CheckIn record(long schoolId, CheckInKey key, Instant occurredAt) {
        requireStudent(schoolId, key.studentId());
        if (occurredAt == null) {
            throw invalid("زمان ورود یا خروج را وارد کنید.");
        }
        Instant time = validateTime(schoolId, key.tripDate(), occurredAt);
        long actorUserId = iam.currentUserId().value();
        checkIns.lockSchool(schoolId);
        return checkIns.first(schoolId, key).map(original -> {
            if (!original.occurredAt().equals(time)) {
                throw new TransportationException(new TransportationError.AlreadyRecorded());
            }
            return original;
        }).orElseGet(() -> checkIns.append(schoolId, key, 1, time, actorUserId, null));
    }

    @Override
    @Transactional
    public CheckIn correct(long schoolId, CheckInKey key, Integer expectedRevision, Instant occurredAt, String reason) {
        requireStudent(schoolId, key.studentId());
        if (expectedRevision == null || expectedRevision < 1) {
            throw invalid("شمارهٔ نسخهٔ ثبت سرویس معتبر نیست.");
        }
        String explanation = reason == null ? "" : reason.strip();
        if (explanation.isBlank() || explanation.codePointCount(0, explanation.length()) > MAX_REASON_LENGTH
                || explanation.indexOf('\0') >= 0) {
            throw invalid("دلیل اصلاح را در حداکثر ۵۰۰ نویسه وارد کنید.");
        }
        Instant time = occurredAt == null ? null : validateTime(schoolId, key.tripDate(), occurredAt);
        long actorUserId = iam.currentUserId().value();
        checkIns.lockSchool(schoolId);
        CheckIn current = get(schoolId, key);
        boolean sameTime = Objects.equals(current.occurredAt(), time);
        if (current.revision() > 1 && current.revision() - 1 == expectedRevision && sameTime
                && current.actorUserId() == actorUserId && explanation.equals(current.reason())) {
            return current;
        }
        if (current.revision() != expectedRevision) {
            throw new TransportationException(new TransportationError.Stale());
        }
        if (sameTime) {
            return current;
        }
        return checkIns.append(schoolId, key, current.revision() + 1, time, actorUserId, explanation);
    }

    @Override
    public List<Alert> guardianAlerts(long schoolId, long guardianUserId, Instant since) {
        UserId guardian = new UserId(guardianUserId);
        if (!iam.findActiveRoleCodes(guardian, schoolId).contains("PARENT") || !iam.isUserActive(guardian)
                || !iam.checkAccess(guardian, MODULE, new AccessContext.SchoolContext(schoolId)).isGranted()) {
            return List.of();
        }
        List<Long> studentIds = academic.listWards(guardianUserId, schoolId).stream()
                .filter(ward -> ward.schoolId().equals(schoolId)).map(ward -> ward.id().value()).distinct().toList();
        return studentIds.isEmpty() ? List.of() : checkIns.guardianAlerts(schoolId, studentIds, since);
    }

    private Instant validateTime(long schoolId, LocalDate tripDate, Instant time) {
        ZoneId zone = schoolZone(schoolId);
        if (time.isAfter(Instant.now()) || !time.atZone(zone).toLocalDate().equals(tripDate)) {
            throw invalid("زمان ثبت باید در تاریخ سفر و به وقت مدرسه باشد و نمی‌تواند در آینده باشد.");
        }
        // Normalize once before comparing a retry with PostgreSQL's microsecond value.
        return time.truncatedTo(ChronoUnit.MICROS);
    }

    private ZoneId schoolZone(long schoolId) {
        return schools.findSchool(new SchoolId(schoolId)).map(SchoolInfo::zoneId)
                .orElseThrow(TransportationFacadeImpl::notFound);
    }

    private void requireStudent(long schoolId, long studentId) {
        academic.findStudentInfo(studentId).filter(student -> student.schoolId().equals(schoolId))
                .orElseThrow(TransportationFacadeImpl::notFound);
    }

    private static TransportationException invalid(String detail) {
        return new TransportationException(new TransportationError.Invalid(detail));
    }

    private static TransportationException notFound() {
        return new TransportationException(new TransportationError.NotFound());
    }
}
