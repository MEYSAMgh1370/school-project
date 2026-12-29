package com.example.roshdeandishe.academic.internal;

import com.example.roshdeandishe.academic.CounselingFacade;
import com.example.roshdeandishe.academic.shared.CounselingError;
import com.example.roshdeandishe.academic.shared.CounselingException;
import com.example.roshdeandishe.iam.AccessContext.SchoolContext;
import com.example.roshdeandishe.iam.AccessDecision;
import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.IamFacade.MembershipInfo;
import com.example.roshdeandishe.iam.IamFacade.ModuleCode;
import com.example.roshdeandishe.iam.IamFacade.PermissionCode;
import com.example.roshdeandishe.iam.IamFacade.UserId;
import com.example.roshdeandishe.iam.shared.exception.IamError;
import com.example.roshdeandishe.iam.shared.exception.IamException;
import com.example.roshdeandishe.school.SchoolFacade;
import com.example.roshdeandishe.school.SchoolFacade.SchoolId;
import com.example.roshdeandishe.school.SchoolFacade.SchoolStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
class CounselingFacadeImpl implements CounselingFacade {
    private static final int PAGE_SIZE = 20;
    private static final int FETCH_SIZE = PAGE_SIZE + 1;
    private static final ModuleCode ACADEMIC = new ModuleCode("ACADEMIC");
    private static final PermissionCode NOTES = new PermissionCode("COUNSELING_NOTES_MANAGE");
    private static final Comparator<Choice> CHOICE_ORDER = Comparator.comparing(Choice::name).thenComparingLong(Choice::id);

    private final CounselingRepository appointments;
    private final StudentRepository students;
    private final StudentGuardianRepository guardians;
    private final SchoolFacade schools;
    private final IamFacade iam;

    CounselingFacadeImpl(CounselingRepository appointments, StudentRepository students,
                          StudentGuardianRepository guardians, SchoolFacade schools, IamFacade iam) {
        this.appointments = appointments;
        this.students = students;
        this.guardians = guardians;
        this.schools = schools;
        this.iam = iam;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Appointment> schoolSchedule(long schoolId, int page, SchedulePeriod period) {
        activeActor(schoolId);
        return namedPage(schoolId, appointments.schoolSchedule(schoolId, offset(page), FETCH_SIZE, period), page);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Appointment> mySchedule(long schoolId, int page, SchedulePeriod period) {
        UserId user = activeActor(schoolId);
        var roles = iam.findActiveRoleCodes(user, schoolId);
        if (roles.isEmpty()) {
            throw new IamException(new IamError.MembershipNotFound(user.value(), schoolId));
        }
        var access = iam.checkAccess(user, ACADEMIC, new SchoolContext(schoolId));
        if (access instanceof AccessDecision.Denied denied) {
            throw new IamException(new IamError.ModuleNotEntitled(ACADEMIC.value(), schoolId, denied.reason()));
        }
        var studentIds = new HashSet<Long>();
        if (roles.contains("STUDENT")) {
            students.findByUserIdAndSchoolId(user.value(), schoolId).ifPresent(student -> studentIds.add(student.getId()));
        }
        if (roles.contains("PARENT")) {
            guardians.findByGuardianUserIdAndSchoolId(user.value(), schoolId)
                    .forEach(link -> studentIds.add(link.getStudentId()));
        }
        Long counselorId = canCounsel(user, schoolId) ? user.value() : null;
        return namedPage(schoolId,
                appointments.ownSchedule(schoolId, studentIds, counselorId, offset(page), FETCH_SIZE, period), page);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Appointment> assignedSchedule(long schoolId, int page, SchedulePeriod period) {
        UserId counselor = activeActor(schoolId);
        return namedPage(schoolId,
                appointments.ownSchedule(schoolId, Set.of(), counselor.value(), offset(page), FETCH_SIZE, period), page);
    }

    @Override
    @Transactional(readOnly = true)
    public Appointment scheduledAppointment(long schoolId, long appointmentId) {
        activeActor(schoolId);
        return named(schoolId, appointment(schoolId, appointmentId));
    }

    @Override
    @Transactional(readOnly = true)
    public BookingChoices bookingChoices(long schoolId) {
        activeActor(schoolId);
        List<StudentEntity> roster = students.findBySchoolId(schoolId);
        Map<Long, String> names = iam.findUserNames(roster.stream().map(StudentEntity::getUserId).toList());
        List<Choice> studentChoices = roster.stream()
                .map(student -> new Choice(student.getId(), names.getOrDefault(student.getUserId(), "دانش‌آموز")))
                .sorted(CHOICE_ORDER)
                .toList();

        List<MembershipInfo> activeMembers = iam.findMembershipsBySchool(schoolId).stream()
                .filter(MembershipInfo::active)
                .toList();
        var permissions = iam.findPermissionCodesByRole(schoolId,
                activeMembers.stream().map(MembershipInfo::roleCode).distinct().toList());
        List<Choice> counselorChoices = activeMembers.stream()
                .filter(member -> permissions.getOrDefault(member.roleCode(), List.of()).contains(NOTES.value()))
                .map(member -> new Choice(member.userId().value(), member.fullName()))
                .distinct()
                .filter(choice -> iam.isUserActive(new UserId(choice.id())))
                .sorted(CHOICE_ORDER)
                .toList();
        return new BookingChoices(studentChoices, counselorChoices);
    }

    @Override
    @Transactional
    public Appointment book(long schoolId, Long studentId, Long counselorId, Instant startsAt, Instant endsAt) {
        activeActor(schoolId);
        if (studentId == null || counselorId == null || studentId <= 0 || counselorId <= 0) {
            throw invalid("دانش‌آموز و مشاور را انتخاب کنید.");
        }
        Interval time = interval(startsAt, endsAt);
        if (students.findById(studentId).filter(student -> student.getSchoolId().equals(schoolId)).isEmpty()) {
            throw notFound();
        }
        requireCounselor(new UserId(counselorId), schoolId);
        // A single school-scoped transaction lock covers both participant overlap checks.
        appointments.lockSchedule(schoolId);
        rejectOverlap(schoolId, studentId, counselorId, 0, time);
        return named(schoolId, appointments.insert(schoolId, studentId, counselorId, time.start(), time.end()));
    }

    @Override
    @Transactional
    public Appointment reschedule(long schoolId, long appointmentId, Instant startsAt, Instant endsAt,
                                  Long expectedRevision) {
        activeActor(schoolId);
        long revision = requireRevision(expectedRevision);
        appointments.lockSchedule(schoolId);
        Appointment current = appointment(schoolId, appointmentId);
        checkRevision(current, revision);
        requireOpen(current);
        requireCounselor(new UserId(current.counselorUserId()), schoolId);
        Interval time = interval(startsAt, endsAt);
        rejectOverlap(schoolId, current.studentId(), current.counselorUserId(), appointmentId, time);
        return named(schoolId, appointments.reschedule(schoolId, appointmentId, time.start(), time.end()));
    }

    @Override
    @Transactional
    public Appointment cancel(long schoolId, long appointmentId, Long expectedRevision) {
        activeActor(schoolId);
        long revision = requireRevision(expectedRevision);
        appointments.lockSchedule(schoolId);
        Appointment current = appointment(schoolId, appointmentId);
        // A successful cancellation increments the revision once. Accept a retry of that request.
        if (current.canceledAt() != null && revision == current.revision() - 1) {
            return named(schoolId, current);
        }
        checkRevision(current, revision);
        Appointment canceled = current.canceledAt() == null ? appointments.cancel(schoolId, appointmentId) : current;
        return named(schoolId, canceled);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Note> notes(long schoolId, long appointmentId, int page) {
        requireAssignment(schoolId, appointmentId, false);
        return page(appointments.notes(schoolId, appointmentId, offset(page), FETCH_SIZE), page);
    }

    @Override
    @Transactional
    public Note addNote(long schoolId, long appointmentId, String body) {
        requireOpen(requireAssignment(schoolId, appointmentId, true));
        String clean = body == null ? "" : body.strip();
        if (clean.isBlank() || clean.length() > 4000 || clean.indexOf('\0') >= 0) {
            throw invalid("متن یادداشت را با حداکثر ۴۰۰۰ نویسه وارد کنید.");
        }
        return appointments.insertNote(schoolId, appointmentId, clean);
    }

    private Appointment requireAssignment(long schoolId, long appointmentId, boolean lock) {
        UserId counselor = activeActor(schoolId);
        return appointments.findAssigned(schoolId, appointmentId, counselor.value(), lock)
                .orElseThrow(CounselingFacadeImpl::notFound);
    }

    private Appointment appointment(long schoolId, long id) {
        return appointments.find(schoolId, id).orElseThrow(CounselingFacadeImpl::notFound);
    }

    private Page<Appointment> namedPage(long schoolId, List<Appointment> rows, int pageNumber) {
        Page<Appointment> result = page(rows, pageNumber);
        return new Page<>(named(schoolId, result.items()), pageNumber, result.hasNext());
    }

    private Appointment named(long schoolId, Appointment row) {
        return named(schoolId, List.of(row)).getFirst();
    }

    private List<Appointment> named(long schoolId, List<Appointment> rows) {
        if (rows.isEmpty()) return List.of();
        var studentIds = rows.stream().map(Appointment::studentId).distinct().toList();
        Map<Long, Long> studentUsers = new HashMap<>();
        students.findBySchoolIdAndIdIn(schoolId, studentIds)
                .forEach(student -> studentUsers.put(student.getId(), student.getUserId()));
        var userIds = new HashSet<>(studentUsers.values());
        rows.forEach(row -> userIds.add(row.counselorUserId()));
        Map<Long, String> names = iam.findUserNames(userIds);
        return rows.stream().map(row -> new Appointment(row.id(), row.studentId(), row.counselorUserId(),
                row.startsAt(), row.endsAt(), row.canceledAt(), names.get(studentUsers.get(row.studentId())),
                names.get(row.counselorUserId()), row.revision())).toList();
    }

    private void rejectOverlap(long schoolId, long studentId, long counselorId, long excludedId, Interval time) {
        if (appointments.overlaps(schoolId, studentId, counselorId, excludedId, time.start(), time.end())) {
            throw new CounselingException(new CounselingError.Overlap());
        }
    }

    private boolean canCounsel(UserId user, long schoolId) {
        return iam.checkPermission(user, NOTES, new SchoolContext(schoolId)) instanceof AccessDecision.Granted;
    }

    private void requireCounselor(UserId counselor, long schoolId) {
        if (!iam.isUserActive(counselor) || !canCounsel(counselor, schoolId)) {
            throw invalid("مشاور باید مجوز یادداشت مشاوره در این مدرسه داشته باشد.");
        }
    }

    private UserId activeActor(long schoolId) {
        UserId actor = iam.currentUserId();
        if (!iam.isUserActive(actor) || schools.findSchool(new SchoolId(schoolId))
                .filter(school -> school.status() == SchoolStatus.ACTIVE).isEmpty()) {
            throw notFound();
        }
        return actor;
    }

    private static void requireOpen(Appointment appointment) {
        if (appointment.canceledAt() != null) throw new CounselingException(new CounselingError.Canceled());
    }

    private static long requireRevision(Long revision) {
        if (revision == null || revision < 1) throw invalid("نسخهٔ جلسه را وارد کنید.");
        return revision;
    }

    private static void checkRevision(Appointment appointment, long revision) {
        if (appointment.revision() != revision) throw new CounselingException(new CounselingError.Stale());
    }

    private static Interval interval(Instant start, Instant end) {
        if (start == null || end == null) throw invalid("زمان شروع و پایان جلسه را وارد کنید.");
        var normalizedStart = start.truncatedTo(ChronoUnit.MICROS);
        var normalizedEnd = end.truncatedTo(ChronoUnit.MICROS);
        if (!normalizedStart.isBefore(normalizedEnd)
                || normalizedStart.isBefore(Instant.parse("0001-01-01T00:00:00Z"))
                || !normalizedEnd.isBefore(Instant.parse("+10000-01-01T00:00:00Z"))) {
            throw invalid("زمان پایان باید بعد از شروع جلسه باشد.");
        }
        return new Interval(normalizedStart, normalizedEnd);
    }

    private static long offset(int page) {
        if (page < 0) throw invalid("شمارهٔ صفحه نامعتبر است.");
        return (long) page * PAGE_SIZE;
    }

    private static <T> Page<T> page(List<T> rows, int page) {
        return new Page<>(List.copyOf(rows.subList(0, Math.min(PAGE_SIZE, rows.size()))), page, rows.size() > PAGE_SIZE);
    }

    private static CounselingException invalid(String detail) {
        return new CounselingException(new CounselingError.Invalid(detail));
    }

    private static CounselingException notFound() {
        return new CounselingException(new CounselingError.NotFound());
    }

    private record Interval(Instant start, Instant end) {}
}
