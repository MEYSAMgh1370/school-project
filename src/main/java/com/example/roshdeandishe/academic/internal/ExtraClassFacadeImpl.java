package com.example.roshdeandishe.academic.internal;

import com.example.roshdeandishe.academic.AcademicFacade;
import com.example.roshdeandishe.academic.ExtraClassFacade;
import com.example.roshdeandishe.academic.StudentStatus;
import com.example.roshdeandishe.academic.shared.ExtraClassError;
import com.example.roshdeandishe.academic.shared.ExtraClassException;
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
import com.example.roshdeandishe.school.SchoolFacade.SchoolInfo;
import com.example.roshdeandishe.school.SchoolFacade.SchoolStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
class ExtraClassFacadeImpl implements ExtraClassFacade {
    private static final int PAGE_SIZE = 20;
    private static final int FETCH_SIZE = PAGE_SIZE + 1;
    private static final int MAX_TITLE_LENGTH = 200;
    private static final Instant FIRST_INSTANT = Instant.parse("0001-01-01T00:00:00Z");
    private static final Instant EXCLUSIVE_LAST_INSTANT = Instant.parse("+10000-01-01T00:00:00Z");
    private static final ModuleCode ACADEMIC = new ModuleCode("ACADEMIC");
    private static final PermissionCode ASSIGNABLE = new PermissionCode("TIMETABLE_ASSIGNABLE");
    private static final Comparator<Choice> CHOICE_ORDER = Comparator.comparing(Choice::name).thenComparingLong(Choice::id);

    private final ExtraClassRepository sessions;
    private final AcademicFacade academic;
    private final StudentRepository students;
    private final StudentGuardianRepository guardians;
    private final IamFacade iam;
    private final SchoolFacade schools;

    ExtraClassFacadeImpl(ExtraClassRepository sessions, AcademicFacade academic, StudentRepository students,
                         StudentGuardianRepository guardians, IamFacade iam, SchoolFacade schools) {
        this.sessions = sessions;
        this.academic = academic;
        this.students = students;
        this.guardians = guardians;
        this.iam = iam;
        this.schools = schools;
    }

    @Override
    @Transactional(readOnly = true)
    public Page list(long schoolId, int page, Period period) {
        SchoolInfo school = activeSchool(iam.currentUserId(), schoolId);
        return namedPage(sessions.list(schoolId, offset(page), FETCH_SIZE, period), page, school.zoneId().getId());
    }

    @Override
    @Transactional(readOnly = true)
    public Choices choices(long schoolId) {
        activeActor(schoolId);
        List<Choice> classes = academic.listClasses(schoolId).stream()
                .map(row -> new Choice(row.id().value(), row.name())).sorted(CHOICE_ORDER).toList();
        List<MembershipInfo> members = iam.findMembershipsBySchool(schoolId).stream().filter(MembershipInfo::active).toList();
        var permissions = iam.findPermissionCodesByRole(schoolId, members.stream().map(MembershipInfo::roleCode).distinct().toList());
        List<Choice> teachers = members.stream()
                .filter(member -> permissions.getOrDefault(member.roleCode(), List.of()).contains(ASSIGNABLE.value()))
                .map(member -> new Choice(member.userId().value(), member.fullName())).distinct()
                .filter(teacher -> iam.isUserActive(new UserId(teacher.id())))
                .sorted(CHOICE_ORDER).toList();
        return new Choices(classes, teachers);
    }

    @Override
    @Transactional(readOnly = true)
    public Session get(long schoolId, long id) {
        activeActor(schoolId);
        return named(requireSession(schoolId, id));
    }

    @Override
    @Transactional
    public Session create(long schoolId, Long classId, Long teacherUserId, String title,
                          Instant startsAt, Instant endsAt) {
        activeActor(schoolId);
        if (classId == null || classId <= 0 || teacherUserId == null || teacherUserId <= 0) {
            throw invalid("کلاس و معلم را انتخاب کنید.");
        }
        String cleanTitle = title == null ? "" : title.strip();
        if (cleanTitle.isBlank() || cleanTitle.codePointCount(0, cleanTitle.length()) > MAX_TITLE_LENGTH
                || cleanTitle.indexOf('\0') >= 0) {
            throw invalid("عنوان کلاس را با حداکثر ۲۰۰ نویسه وارد کنید.");
        }
        Interval time = interval(startsAt, endsAt);
        if (academic.findClass(schoolId, classId).isEmpty()) {
            throw notFound();
        }
        if (!iam.isUserActive(new UserId(teacherUserId)) || !canTeach(new UserId(teacherUserId), schoolId)) {
            throw invalid("معلم باید در این مدرسه فعال و قابل انتخاب در برنامهٔ کلاسی باشد.");
        }
        // Serialize writes that can change the overlap check for this school.
        sessions.lockSchedule(schoolId);
        if (sessions.overlaps(schoolId, classId, teacherUserId, time.start(), time.end())) {
            throw new ExtraClassException(new ExtraClassError.Overlap());
        }
        long id = sessions.insert(schoolId, classId, teacherUserId, cleanTitle, time.start(), time.end());
        return named(requireSession(schoolId, id));
    }

    @Override
    @Transactional
    public Session cancel(long schoolId, long id) {
        activeActor(schoolId);
        sessions.lockSchedule(schoolId);
        sessions.cancel(schoolId, id);
        return named(requireSession(schoolId, id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page myList(long schoolId, int page, Period period) {
        Viewer viewer = viewer(schoolId);
        return namedPage(sessions.listForViewer(schoolId, viewer.classIds(), viewer.teacherId(),
                offset(page), FETCH_SIZE, period), page, viewer.timeZone());
    }

    @Override
    @Transactional(readOnly = true)
    public Session myGet(long schoolId, long id) {
        Viewer viewer = viewer(schoolId);
        Session session = requireSession(schoolId, id);
        if (!viewer.canView(session)) {
            throw notFound();
        }
        return named(session);
    }

    private Viewer viewer(long schoolId) {
        UserId user = iam.currentUserId();
        SchoolInfo school = activeSchool(user, schoolId);
        Set<String> roles = iam.findActiveRoleCodes(user, schoolId);
        if (roles.isEmpty()) {
            throw new IamException(new IamError.MembershipNotFound(user.value(), schoolId));
        }
        var access = iam.checkAccess(user, ACADEMIC, new SchoolContext(schoolId));
        if (access instanceof AccessDecision.Denied denied) {
            throw new IamException(new IamError.ModuleNotEntitled(ACADEMIC.value(), schoolId, denied.reason()));
        }
        var classIds = new HashSet<Long>();
        if (roles.contains("STUDENT")) {
            students.findByUserIdAndSchoolId(user.value(), schoolId).filter(ExtraClassFacadeImpl::hasActiveClass)
                    .ifPresent(student -> classIds.add(student.getClassId()));
        }
        if (roles.contains("PARENT")) {
            var wardIds = guardians.findByGuardianUserIdAndSchoolId(user.value(), schoolId).stream()
                    .map(StudentGuardianEntity::getStudentId).distinct().toList();
            if (!wardIds.isEmpty()) {
                students.findBySchoolIdAndIdIn(schoolId, wardIds).stream().filter(ExtraClassFacadeImpl::hasActiveClass)
                        .filter(student -> iam.findActiveRoleCodes(new UserId(student.getUserId()), schoolId).contains("STUDENT"))
                        .forEach(student -> classIds.add(student.getClassId()));
            }
        }
        return new Viewer(classIds, canTeach(user, schoolId) ? user.value() : null, school.zoneId().getId());
    }

    private UserId activeActor(long schoolId) {
        UserId actor = iam.currentUserId();
        activeSchool(actor, schoolId);
        return actor;
    }

    private SchoolInfo activeSchool(UserId actor, long schoolId) {
        if (!iam.isUserActive(actor)) {
            throw notFound();
        }
        return schools.findSchool(new SchoolId(schoolId)).filter(school -> school.status() == SchoolStatus.ACTIVE)
                .orElseThrow(ExtraClassFacadeImpl::notFound);
    }

    private boolean canTeach(UserId user, long schoolId) {
        return iam.checkPermission(user, ASSIGNABLE, new SchoolContext(schoolId)).isGranted();
    }

    private Session requireSession(long schoolId, long id) {
        return sessions.find(schoolId, id).orElseThrow(ExtraClassFacadeImpl::notFound);
    }

    private Page namedPage(List<Session> rows, int page, String timeZone) {
        var visible = rows.subList(0, Math.min(PAGE_SIZE, rows.size()));
        if (visible.isEmpty()) {
            return new Page(List.of(), page, false, timeZone);
        }
        Map<Long, String> names = iam.findUserNames(visible.stream().map(Session::teacherUserId).distinct().toList());
        return new Page(visible.stream().map(row -> withTeacherName(row, names.get(row.teacherUserId()))).toList(),
                page, rows.size() > PAGE_SIZE, timeZone);
    }

    private Session named(Session row) {
        return withTeacherName(row, iam.findUserNames(List.of(row.teacherUserId())).get(row.teacherUserId()));
    }

    private static Session withTeacherName(Session row, String name) {
        return new Session(row.id(), row.classId(), row.className(), row.teacherUserId(), name,
                row.title(), row.startsAt(), row.endsAt(), row.canceledAt());
    }

    private static boolean hasActiveClass(StudentEntity student) {
        return student.getStatus() == StudentStatus.ACTIVE && student.getClassId() != null;
    }

    private static Interval interval(Instant start, Instant end) {
        if (start == null || end == null) {
            throw invalid("زمان شروع و پایان کلاس را وارد کنید.");
        }
        Instant normalizedStart = start.truncatedTo(ChronoUnit.MICROS);
        Instant normalizedEnd = end.truncatedTo(ChronoUnit.MICROS);
        if (!normalizedStart.isBefore(normalizedEnd) || normalizedStart.isBefore(FIRST_INSTANT)
                || !normalizedEnd.isBefore(EXCLUSIVE_LAST_INSTANT)) {
            throw invalid("زمان پایان باید بعد از شروع کلاس و در بازهٔ معتبر باشد.");
        }
        return new Interval(normalizedStart, normalizedEnd);
    }

    private static long offset(int page) {
        if (page < 0) {
            throw invalid("شمارهٔ صفحه نامعتبر است.");
        }
        return (long) page * PAGE_SIZE;
    }

    private static ExtraClassException invalid(String detail) {
        return new ExtraClassException(new ExtraClassError.Invalid(detail));
    }

    private static ExtraClassException notFound() {
        return new ExtraClassException(new ExtraClassError.NotFound());
    }

    private record Interval(Instant start, Instant end) {}

    private record Viewer(Set<Long> classIds, Long teacherId, String timeZone) {
        boolean canView(Session session) {
            return classIds.contains(session.classId()) || (teacherId != null && teacherId == session.teacherUserId());
        }
    }
}
