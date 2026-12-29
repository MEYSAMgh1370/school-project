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
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
class HomeworkFacadeImpl implements HomeworkFacade {
    private static final int REVIEW_HISTORY_LOCK = 0x48575256;
    private static final String UNKNOWN_USER = "کاربر";

    private final HomeworkAssignmentRepository assignments;
    private final HomeworkReviewRepository reviews;
    private final HomeworkSubmissionRepository submissions;
    private final StudentRepository students;
    private final ClassRepository classes;
    private final TimetableFacade timetable;
    private final SchoolFacade schools;
    private final IamFacade iam;

    HomeworkFacadeImpl(HomeworkAssignmentRepository assignments, HomeworkReviewRepository reviews,
                       HomeworkSubmissionRepository submissions,
                       StudentRepository students, ClassRepository classes, TimetableFacade timetable,
                       SchoolFacade schools, IamFacade iam) {
        this.assignments = assignments;
        this.reviews = reviews;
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
    public List<TeacherAssignment> assignments(Long schoolId, Long teacherId) {
        Map<Long, TeachingClass> taught = taughtClasses(schoolId, teacherId);
        if (taught.isEmpty()) {
            return List.of();
        }
        var rows = assignments.findBySchoolIdAndAuthorIdAndClassIdInOrderByDueAtAscIdDesc(
                schoolId, teacherId, taught.keySet());
        if (rows.isEmpty()) {
            return List.of();
        }
        var latestReviews = reviews.findLatestBySchoolIdAndAssignmentIds(schoolId,
                        rows.stream().map(HomeworkAssignmentEntity::getId).toList()).stream()
                .collect(Collectors.toMap(HomeworkReviewEntity::getAssignmentId, Function.identity()));
        return rows.stream().map(row -> teacherAssignment(row, taught.get(row.getClassId()).name(),
                latestReviews.get(row.getId()))).toList();
    }

    @Override
    @Transactional
    public TeacherAssignment create(Long schoolId, Long teacherId, Long classId, String title, String instructions,
                                    Instant dueAt) {
        if (classId == null) {
            throw new AcademicException(new AcademicError.InvalidHomework("کلاس را انتخاب کنید."));
        }
        TeachingClass cls = requireTeachingClass(schoolId, teacherId, classId);
        Instant deadline = requireFutureDeadline(dueAt, now());
        var row = new HomeworkAssignmentEntity(schoolId, classId, teacherId,
                requireText(title, 160, "عنوان"), requireText(instructions, 10000, "شرح تکلیف"), deadline);
        return teacherAssignment(assignments.save(row), cls.name(), null);
    }

    @Override
    @Transactional
    public TeacherAssignment publish(Long schoolId, Long teacherId, Long assignmentId) {
        var row = assignments.findLockedBySchoolIdAndIdAndAuthorId(schoolId, assignmentId, teacherId)
                .orElseThrow(HomeworkFacadeImpl::notFound);
        TeachingClass cls = requireTeachingClass(schoolId, teacherId, row.getClassId());
        var review = reviews.findTopBySchoolIdAndAssignmentIdOrderByIdDesc(schoolId, assignmentId);
        if (row.getPublishedAt() == null) {
            if (review.isPresent() || isReviewRequired(schoolId)) {
                throw reviewConflict("برای انتشار این تکلیف، فرایند بررسی را از صفحهٔ تکلیف دنبال کنید.");
            }
            Instant now = now();
            requireOpen(row, now);
            row.publish(now);
        }
        return teacherAssignment(row, cls.name(), review.orElse(null));
    }

    @Override
    public boolean isReviewRequired(Long schoolId) {
        return schools.isHomeworkApprovalRequired(new SchoolId(schoolId));
    }

    @Override
    @Transactional
    public TeacherAssignment submitForReview(Long schoolId, Long teacherId, Long assignmentId, Long previousReviewId,
                                             String title, String instructions, Instant dueAt) {
        var row = assignments.findLockedBySchoolIdAndIdAndAuthorId(schoolId, assignmentId, teacherId)
                .orElseThrow(HomeworkFacadeImpl::notFound);
        TeachingClass cls = requireTeachingClass(schoolId, teacherId, row.getClassId());
        var previousReview = reviews.findTopBySchoolIdAndAssignmentIdOrderByIdDesc(schoolId, assignmentId);
        Long latestReviewId = previousReview.map(HomeworkReviewEntity::getId).orElse(null);
        if (row.getPublishedAt() != null || !Objects.equals(previousReviewId, latestReviewId)) {
            throw reviewConflict("وضعیت تکلیف تغییر کرده است. فهرست تکالیف را دوباره بارگذاری کنید.");
        }
        Instant submittedAt = now();
        if (previousReview.isPresent()) {
            if (previousReview.get().getStatus() != ReviewStatus.CHANGES_REQUESTED) {
                throw reviewConflict("در وضعیت فعلی نمی‌توانید این تکلیف را برای بررسی بفرستید.");
            }
            Instant deadline = requireFutureDeadline(dueAt, submittedAt);
            row.revise(requireText(title, 160, "عنوان"), requireText(instructions, 10000, "شرح تکلیف"), deadline);
        } else {
            if (!isReviewRequired(schoolId)) {
                throw reviewConflict("این مدرسه تأیید تکلیف را الزامی نکرده است. پس از تازه‌سازی، تکلیف را منتشر کنید.");
            }
            if (title != null || instructions != null || dueAt != null) {
                throw new AcademicException(new AcademicError.InvalidHomework(
                        "برای ارسال پیش‌نویس به صف تأیید، عنوان، شرح تکلیف و مهلت ارسال را دوباره نفرستید."));
            }
            requireOpen(row, submittedAt);
        }
        var review = reviews.save(new HomeworkReviewEntity(row, submittedAt));
        return teacherAssignment(row, cls.name(), review);
    }

    @Override
    public List<ReviewItem> assignmentReviews(Long schoolId, Long teacherId, Long assignmentId) {
        var row = assignments.findBySchoolIdAndIdAndAuthorId(schoolId, assignmentId, teacherId)
                .orElseThrow(HomeworkFacadeImpl::notFound);
        TeachingClass cls = requireTeachingClass(schoolId, teacherId, row.getClassId());
        Map<Long, String> names = new HashMap<>();
        return reviews.findBySchoolIdAndAssignmentIdOrderByIdDesc(schoolId, assignmentId).stream()
                .map(review -> reviewItem(review, row, cls.name(), names)).toList();
    }

    @Override
    public long pendingReviewCount(Long schoolId) {
        return reviews.countBySchoolIdAndDecidedAtIsNull(schoolId);
    }

    @Override
    public List<ReviewItem> reviewQueue(Long schoolId, boolean history) {
        var rows = history ? reviews.findBySchoolIdAndDecidedAtIsNotNullOrderByDecidedAtDescIdDesc(schoolId)
                : reviews.findBySchoolIdAndDecidedAtIsNullOrderBySubmittedAtAscIdAsc(schoolId);
        if (rows.isEmpty()) {
            return List.of();
        }
        var byAssignment = assignments.findBySchoolIdAndIdIn(schoolId,
                        rows.stream().map(HomeworkReviewEntity::getAssignmentId).distinct().toList()).stream()
                .collect(Collectors.toMap(HomeworkAssignmentEntity::getId, Function.identity()));
        var byClass = classes.findAllById(byAssignment.values().stream()
                        .map(HomeworkAssignmentEntity::getClassId).distinct().toList()).stream()
                .collect(Collectors.toMap(ClassEntity::getId, ClassEntity::getName));
        Map<Long, String> names = new HashMap<>();
        return rows.stream().map(review -> {
            var row = byAssignment.get(review.getAssignmentId());
            return reviewItem(review, row, byClass.get(row.getClassId()), names);
        }).toList();
    }

    @Override
    public ReviewHistoryPage reviewHistory(Long schoolId, int page, int size, String query, Instant asOf) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE || query.length() > 250) {
            throw new AcademicException(new AcademicError.InvalidHomework("شمارهٔ صفحه، اندازهٔ صفحه یا عبارت جست‌وجو نامعتبر است."));
        }
        if (asOf == null) {
            // A decision dated before the cutoff must have committed before this page is read.
            reviews.lockDecisionHistory(REVIEW_HISTORY_LOCK, schoolId.hashCode());
        }
        Instant cutoff = asOf == null ? now() : asOf;
        String search = HomeworkReviewSearch.normalize(query);
        List<Long> matchingUsers = search.isEmpty() ? List.of() : matchingHistoryUsers(schoolId, cutoff, search);
        var history = reviews.findHistory(schoolId, cutoff, search, matchingUsers,
                HomeworkReviewSearch.TRANSLATE_FROM, HomeworkReviewSearch.MATCH_TO,
                PageRequest.of(page, size));
        Map<Long, String> authorNames = iam.findUserNames(history.getContent().stream()
                .map(HomeworkReviewRepository.HistoryRow::getAuthorId).distinct().toList());
        List<ReviewSummary> summaries = history.stream().map(row -> new ReviewSummary(row.getId(), row.getTitle(),
                row.getClassName(), authorNames.getOrDefault(row.getAuthorId(), UNKNOWN_USER), row.getDueAt(),
                row.getDecidedAt(), row.getStatus())).toList();
        return new ReviewHistoryPage(summaries, page, history.getTotalPages(), cutoff);
    }

    private List<Long> matchingHistoryUsers(Long schoolId, Instant cutoff, String search) {
        var actors = reviews.findHistoryActorIds(schoolId, cutoff);
        var actorNames = iam.findUserNames(actors);
        return actors.stream()
                .filter(actor -> HomeworkReviewSearch.normalize(actorNames.getOrDefault(actor, UNKNOWN_USER)).contains(search))
                .toList();
    }

    @Override
    public ReviewItem reviewDetails(Long schoolId, Long reviewId) {
        var review = reviews.findBySchoolIdAndId(schoolId, reviewId).orElseThrow(HomeworkFacadeImpl::reviewNotFound);
        var row = assignments.findBySchoolIdAndId(schoolId, review.getAssignmentId())
                .orElseThrow(HomeworkFacadeImpl::reviewNotFound);
        return reviewItemWithClass(review, row);
    }

    @Override
    @Transactional
    public ReviewItem decideReview(Long schoolId, Long reviewerId, Long reviewId, ReviewStatus decision, String note) {
        // Read the round only after locking the assignment, so Hibernate cannot retain a stale pending entity.
        Long assignmentId = reviews.findAssignmentId(schoolId, reviewId).orElseThrow(HomeworkFacadeImpl::reviewNotFound);
        var row = assignments.findLockedBySchoolIdAndId(schoolId, assignmentId)
                .orElseThrow(HomeworkFacadeImpl::reviewNotFound);
        if (row.getAuthorId().equals(reviewerId)) {
            throw new AcademicException(new AcademicError.HomeworkSelfReview());
        }
        var review = reviews.findBySchoolIdAndId(schoolId, reviewId).orElseThrow(HomeworkFacadeImpl::reviewNotFound);
        String text = validateDecision(decision, note);
        if (review.getStatus() == ReviewStatus.PENDING) {
            reviews.lockDecisionHistory(REVIEW_HISTORY_LOCK, schoolId.hashCode());
            if (decision == ReviewStatus.APPROVED) {
                requireEligibleAuthor(row);
            }
            Instant decidedAt = now();
            if (decision == ReviewStatus.APPROVED) {
                requireOpen(row, decidedAt);
                row.publish(decidedAt);
            }
            review.decide(decision, reviewerId, decidedAt, text);
        } else if (decision != review.getStatus() || !reviewerId.equals(review.getReviewerId())
                || !Objects.equals(text, review.getNote())) {
            throw reviewConflict("این درخواست قبلاً بررسی شده است. فهرست بررسی‌ها را دوباره بارگذاری کنید.");
        }
        return reviewItemWithClass(review, row);
    }

    private void requireEligibleAuthor(HomeworkAssignmentEntity assignment) {
        var author = new IamFacade.UserId(assignment.getAuthorId());
        var school = new AccessContext.SchoolContext(assignment.getSchoolId());
        if (!iam.isUserActive(author)
                || !iam.checkPermission(author, new IamFacade.PermissionCode("HOMEWORK_MANAGE"), school).isGranted()
                || !taughtClasses(assignment.getSchoolId(), author.value()).containsKey(assignment.getClassId())) {
            throw new AcademicException(new AcademicError.HomeworkAuthorIneligible());
        }
    }

    private ReviewItem reviewItemWithClass(HomeworkReviewEntity review, HomeworkAssignmentEntity assignment) {
        var cls = classes.findById(assignment.getClassId()).orElseThrow(HomeworkFacadeImpl::reviewNotFound);
        return reviewItem(review, assignment, cls.getName(), new HashMap<>());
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

    private static Instant requireFutureDeadline(Instant dueAt, Instant now) {
        Instant deadline = dueAt == null ? null : dueAt.truncatedTo(ChronoUnit.MICROS);
        if (deadline == null || !deadline.isAfter(now)) {
            throw new AcademicException(new AcademicError.InvalidHomework("مهلت تحویل باید در آینده باشد."));
        }
        return deadline;
    }

    private static String validateDecision(ReviewStatus decision, String note) {
        if (decision == null || decision == ReviewStatus.PENDING) {
            throw new AcademicException(new AcademicError.InvalidHomework("نتیجهٔ بررسی تکلیف را انتخاب کنید."));
        }
        String text = note == null ? "" : note;
        if (decision == ReviewStatus.APPROVED && text.length() <= 2000 && text.isBlank()) {
            return null;
        }
        return requireText(text, 2000, "یادداشت بررسی");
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

    private static TeacherAssignment teacherAssignment(HomeworkAssignmentEntity row, String className,
                                                       HomeworkReviewEntity review) {
        if (review == null) {
            return new TeacherAssignment(row.getId(), row.getClassId(), className, row.getTitle(), row.getInstructions(),
                    row.getDueAt(), row.getPublishedAt(), null, null);
        }
        // The round is a consistent snapshot even when a decision follows the assignment list query.
        Instant publishedAt = review.getStatus() == ReviewStatus.APPROVED ? review.getDecidedAt() : null;
        return new TeacherAssignment(row.getId(), row.getClassId(), className, review.getTitle(), review.getInstructions(),
                review.getDueAt(), publishedAt, review.getStatus(), review.getId());
    }

    private ReviewItem reviewItem(HomeworkReviewEntity review, HomeworkAssignmentEntity assignment, String className,
                                  Map<Long, String> names) {
        String authorName = names.computeIfAbsent(assignment.getAuthorId(), this::userName);
        String reviewerName = review.getReviewerId() == null ? null : names.computeIfAbsent(review.getReviewerId(), this::userName);
        return new ReviewItem(review.getId(), assignment.getId(), review.getTitle(), review.getInstructions(), className,
                authorName, review.getDueAt(), review.getSubmittedAt(), review.getStatus(), reviewerName,
                review.getDecidedAt(), review.getNote());
    }

    private String userName(Long userId) {
        return iam.findUser(new IamFacade.UserId(userId)).map(IamFacade.UserProfile::fullName).orElse(UNKNOWN_USER);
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

    private static AcademicException reviewNotFound() {
        return new AcademicException(new AcademicError.HomeworkReviewNotFound());
    }

    private static AcademicException reviewConflict(String reason) {
        return new AcademicException(new AcademicError.HomeworkReviewConflict(reason));
    }
}
