package com.example.roshdeandishe.academic.internal;

import com.example.roshdeandishe.academic.HomeworkFacade;
import com.example.roshdeandishe.academic.StudentStatus;
import com.example.roshdeandishe.academic.TimetableFacade;
import com.example.roshdeandishe.academic.shared.AcademicError;
import com.example.roshdeandishe.academic.shared.AcademicException;
import com.example.roshdeandishe.iam.AccessContext;
import com.example.roshdeandishe.iam.AccessDecision;
import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.shared.exception.IamError;
import com.example.roshdeandishe.iam.shared.exception.IamException;
import com.example.roshdeandishe.school.SchoolFacade;
import com.example.roshdeandishe.school.SchoolFacade.SchoolId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
class HomeworkFacadeImpl implements HomeworkFacade {
    private final HomeworkAssignmentRepository assignments;
    private final HomeworkSubmissionRepository submissions;
    private final StudentRepository students;
    private final ClassRepository classes;
    private final TimetableFacade timetable;
    private final SchoolFacade schools;
    private final IamFacade iam;

    HomeworkFacadeImpl(HomeworkAssignmentRepository assignments, HomeworkSubmissionRepository submissions,
                       StudentRepository students, ClassRepository classes, TimetableFacade timetable,
                       SchoolFacade schools, IamFacade iam) {
        this.assignments = assignments;
        this.submissions = submissions;
        this.students = students;
        this.classes = classes;
        this.timetable = timetable;
        this.schools = schools;
        this.iam = iam;
    }

    @Override
    public List<TeachingClass> teachingClasses(Long schoolId, Long teacherId) {
        return taughtClasses(schoolId, teacherId).values().stream()
                .sorted(Comparator.comparing(TeachingClass::name).thenComparing(TeachingClass::id))
                .toList();
    }

    @Override
    public List<Assignment> assignments(Long schoolId, Long teacherId) {
        Map<Long, TeachingClass> taught = taughtClasses(schoolId, teacherId);
        if (taught.isEmpty()) {
            return List.of();
        }
        return assignments.findBySchoolIdAndAuthorIdAndClassIdInOrderByDueAtAscIdDesc(schoolId, teacherId, taught.keySet())
                .stream().map(row -> assignment(row, taught.get(row.getClassId()).name())).toList();
    }

    @Override
    @Transactional
    public Assignment create(Long schoolId, Long teacherId, Long classId, String title, String instructions, Instant dueAt) {
        if (classId == null) {
            throw new AcademicException(new AcademicError.InvalidHomework("کلاس را انتخاب کنید."));
        }
        TeachingClass cls = requireTeachingClass(schoolId, teacherId, classId);
        Instant deadline = dueAt == null ? null : dueAt.truncatedTo(ChronoUnit.MICROS);
        if (deadline == null || !deadline.isAfter(now())) {
            throw new AcademicException(new AcademicError.InvalidHomework("مهلت تحویل باید در آینده باشد."));
        }
        var row = new HomeworkAssignmentEntity(schoolId, classId, teacherId,
                requireText(title, 160, "عنوان"), requireText(instructions, 10000, "شرح تکلیف"), deadline);
        return assignment(assignments.save(row), cls.name());
    }

    @Override
    @Transactional
    public Assignment publish(Long schoolId, Long teacherId, Long assignmentId) {
        var row = assignments.findLockedBySchoolIdAndIdAndAuthorId(schoolId, assignmentId, teacherId)
                .orElseThrow(HomeworkFacadeImpl::notFound);
        TeachingClass cls = requireTeachingClass(schoolId, teacherId, row.getClassId());
        if (row.getPublishedAt() == null) {
            Instant now = now();
            requireOpen(row, now);
            row.publish(now);
        }
        return assignment(row, cls.name());
    }

    @Override
    public List<Submission> submissions(Long schoolId, Long teacherId, Long assignmentId) {
        var row = assignments.findBySchoolIdAndIdAndAuthorId(schoolId, assignmentId, teacherId)
                .orElseThrow(HomeworkFacadeImpl::notFound);
        requireTeachingClass(schoolId, teacherId, row.getClassId());
        var submitted = submissions.findBySchoolIdAndAssignmentIdOrderBySubmittedAtAscIdAsc(schoolId, assignmentId);
        Map<Long, StudentEntity> byId = students.findAllById(submitted.stream()
                        .map(HomeworkSubmissionEntity::getStudentId).toList()).stream()
                .collect(Collectors.toMap(StudentEntity::getId, Function.identity()));
        return submitted.stream().map(entry -> submission(entry, byId.get(entry.getStudentId()))).toList();
    }

    @Override
    @Transactional
    public Submission returnFeedback(Long schoolId, Long teacherId, Long assignmentId, Long submissionId,
                                     Long expectedRevision, String feedback) {
        var row = assignments.findLockedBySchoolIdAndIdAndAuthorId(schoolId, assignmentId, teacherId)
                .orElseThrow(HomeworkFacadeImpl::notFound);
        requireTeachingClass(schoolId, teacherId, row.getClassId());
        var entry = submissions.findBySchoolIdAndAssignmentIdAndId(schoolId, assignmentId, submissionId)
                .orElseThrow(HomeworkFacadeImpl::notFound);
        if (expectedRevision == null || expectedRevision < 1) {
            throw new AcademicException(new AcademicError.InvalidHomework("شمارهٔ نسخهٔ پاسخ دانش‌آموز را همراه با بازخورد ارسال کنید."));
        }
        if (entry.getRevision() != expectedRevision) {
            throw new AcademicException(new AcademicError.HomeworkSubmissionChanged());
        }
        String text = requireText(feedback, 10000, "بازخورد");
        if (entry.getReturnedAt() == null) {
            entry.returnFeedback(text, now());
        } else if (!entry.getFeedback().equals(text)) {
            throw new AcademicException(new AcademicError.HomeworkClosed("بازخورد این پاسخ قبلاً ارسال شده است."));
        }
        return submission(entry, students.findById(entry.getStudentId()).orElseThrow(HomeworkFacadeImpl::notFound));
    }

    @Override
    public List<StudentHomework> studentHomework(Long schoolId, Long userId) {
        requireStudentRole(schoolId, userId);
        var student = students.findByUserIdAndSchoolId(userId, schoolId).filter(HomeworkFacadeImpl::hasClass);
        if (student.isEmpty()) {
            return List.of();
        }
        StudentEntity enrolled = student.get();
        var cls = currentClass(schoolId, enrolled.getClassId());
        if (cls.isEmpty()) {
            return List.of();
        }
        var published = assignments.findBySchoolIdAndClassIdAndPublishedAtIsNotNullOrderByDueAtAscIdDesc(
                schoolId, enrolled.getClassId());
        if (published.isEmpty()) {
            return List.of();
        }
        var own = submissions.findBySchoolIdAndStudentIdAndAssignmentIdIn(schoolId, enrolled.getId(),
                published.stream().map(HomeworkAssignmentEntity::getId).toList()).stream()
                .collect(Collectors.toMap(HomeworkSubmissionEntity::getAssignmentId, Function.identity()));
        String name = own.isEmpty() ? "" : studentName(enrolled);
        return published.stream().map(row -> {
            var entry = own.get(row.getId());
            return new StudentHomework(assignment(row, cls.get().getName()), entry == null ? null : submission(entry, name));
        }).toList();
    }

    @Override
    @Transactional
    public Submission submit(Long schoolId, Long userId, Long assignmentId, String answer) {
        requireStudentRole(schoolId, userId);
        // Keep the enrollment stable against a concurrent class transfer until the submission commits.
        var student = students.findLockedByUserIdAndSchoolId(userId, schoolId)
                .filter(HomeworkFacadeImpl::hasClass).orElseThrow(HomeworkFacadeImpl::notFound);
        currentClass(schoolId, student.getClassId()).orElseThrow(HomeworkFacadeImpl::notFound);
        // Publication, answer revisions and feedback share this lock.
        var row = assignments.findLockedBySchoolIdAndIdAndClassIdAndPublishedAtIsNotNull(
                schoolId, assignmentId, student.getClassId()).orElseThrow(HomeworkFacadeImpl::notFound);
        Instant now = now();
        requireOpen(row, now);
        String text = requireText(answer, 10000, "پاسخ");
        var existing = submissions.findBySchoolIdAndAssignmentIdAndStudentId(schoolId, assignmentId, student.getId());
        if (existing.isEmpty()) {
            return submission(submissions.save(new HomeworkSubmissionEntity(
                    schoolId, assignmentId, student.getId(), text, now)), student);
        }
        var entry = existing.get();
        if (entry.getReturnedAt() != null) {
            throw new AcademicException(new AcademicError.HomeworkClosed("معلم بازخورد را فرستاده است. دیگر نمی‌توانید پاسخ را تغییر دهید."));
        }
        if (!entry.getAnswer().equals(text)) {
            entry.submit(text, now);
        }
        return submission(entry, student);
    }

    private Map<Long, TeachingClass> taughtClasses(Long schoolId, Long teacherId) {
        var year = currentYear(schoolId);
        if (year.isEmpty()) {
            return timetable.listClassesTaughtBy(schoolId, teacherId).stream()
                    .map(cls -> new TeachingClass(cls.id().value(), cls.name()))
                    .collect(Collectors.toMap(TeachingClass::id, Function.identity()));
        }
        String current = year.get();
        var scheduledClassIds = timetable.listEntriesForTeacher(schoolId, current, teacherId).stream()
                .map(TimetableFacade.EntryInfo::classId)
                .collect(Collectors.toSet());
        return classes.findBySchoolIdAndYearOrUnattributed(schoolId, current).stream()
                .filter(cls -> teacherId.equals(cls.getTeacherId()) || scheduledClassIds.contains(cls.getId()))
                .map(cls -> new TeachingClass(cls.getId(), cls.getName()))
                .collect(Collectors.toMap(TeachingClass::id, Function.identity()));
    }

    private TeachingClass requireTeachingClass(Long schoolId, Long teacherId, Long classId) {
        var cls = taughtClasses(schoolId, teacherId).get(classId);
        if (cls == null) {
            throw new AcademicException(new AcademicError.ClassNotFound(classId));
        }
        return cls;
    }

    private Optional<ClassEntity> currentClass(Long schoolId, Long classId) {
        var year = currentYear(schoolId);
        return classes.findById(classId).filter(cls -> schoolId.equals(cls.getSchoolId()))
                .filter(cls -> inCurrentYear(year, cls.getAcademicYear()));
    }

    private Optional<String> currentYear(Long schoolId) {
        return schools.findCurrentAcademicYear(new SchoolId(schoolId)).map(SchoolFacade.AcademicYearInfo::code);
    }

    private static boolean inCurrentYear(Optional<String> currentYear, String classYear) {
        return classYear == null || currentYear.isEmpty() || currentYear.get().equals(classYear);
    }

    private void requireStudentRole(Long schoolId, Long userId) {
        var user = new IamFacade.UserId(userId);
        if (!iam.findActiveRoleCodes(user, schoolId).contains("STUDENT")) {
            throw new IamException(new IamError.PermissionDenied("STUDENT", schoolId, "برای دیدن تکالیف یا ارسال پاسخ، باید در این مدرسه عضویت فعال با نقش دانش‌آموز داشته باشید."));
        }
        // /api/me routes are exempt from tenant resolution, so entitlement uses the path school explicitly.
        var decision = iam.checkAccess(user, new IamFacade.ModuleCode("ACADEMIC"), new AccessContext.SchoolContext(schoolId));
        if (decision instanceof AccessDecision.Denied denied) {
            throw new IamException(new IamError.ModuleNotEntitled("ACADEMIC", schoolId, denied.reason()));
        }
    }

    private static boolean hasClass(StudentEntity student) {
        return student.getStatus() == StudentStatus.ACTIVE && student.getClassId() != null;
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private static void requireOpen(HomeworkAssignmentEntity assignment, Instant now) {
        if (!now.isBefore(assignment.getDueAt())) {
            throw new AcademicException(new AcademicError.HomeworkClosed("مهلت تحویل این تکلیف گذشته است."));
        }
    }

    private static String requireText(String value, int maxLength, String label) {
        if (value == null || value.isBlank() || value.length() > maxLength || value.indexOf('\0') >= 0) {
            throw new AcademicException(new AcademicError.InvalidHomework(
                    label + " را وارد کنید. متن می‌تواند حداکثر " + maxLength + " نویسه داشته باشد."));
        }
        return value.strip();
    }

    private static Assignment assignment(HomeworkAssignmentEntity row, String className) {
        return new Assignment(row.getId(), row.getClassId(), className, row.getTitle(), row.getInstructions(),
                row.getDueAt(), row.getPublishedAt());
    }

    private Submission submission(HomeworkSubmissionEntity row, StudentEntity student) {
        return submission(row, studentName(student));
    }

    private static Submission submission(HomeworkSubmissionEntity row, String studentName) {
        return new Submission(row.getId(), studentName, row.getAnswer(), row.getSubmittedAt(),
                row.getRevision(), row.getFeedback(), row.getReturnedAt());
    }

    private String studentName(StudentEntity student) {
        return iam.findUser(new IamFacade.UserId(student.getUserId())).map(IamFacade.UserProfile::fullName)
                .orElse("دانش‌آموز");
    }

    private static AcademicException notFound() {
        return new AcademicException(new AcademicError.HomeworkNotFound());
    }
}
