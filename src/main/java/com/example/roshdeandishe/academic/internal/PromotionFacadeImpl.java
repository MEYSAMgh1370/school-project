package com.example.roshdeandishe.academic.internal;

import com.example.roshdeandishe.academic.PromotionFacade;
import com.example.roshdeandishe.academic.PromotionOutcome;
import com.example.roshdeandishe.academic.StudentStatus;
import com.example.roshdeandishe.academic.shared.AcademicError;
import com.example.roshdeandishe.academic.shared.AcademicException;
import com.example.roshdeandishe.academic.shared.AcademicYearCodes;
import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.shared.exception.IamException;
import com.example.roshdeandishe.school.SchoolFacade;
import com.example.roshdeandishe.school.SchoolFacade.AcademicYearInfo;
import com.example.roshdeandishe.school.SchoolFacade.SchoolId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * تعیین سال تحصیلی سوابق، ارتقای پایه، لغو ارتقا و تعیین کلاس مقصد.
 * مقصد ارتقا همیشه سال تحصیلی جاری مدرسه است. وضعیت قبلی هر دانش‌آموز برای لغو ارتقا حفظ می‌شود.
 * صدور فاکتور سال تحصیلی به عهدهٔ ماژول مالی است (openspec/changes/academic-year.md، بخش «Phase 3 design»).
 */
@Service
class PromotionFacadeImpl implements PromotionFacade {

    private static final String STUDENT_ROLE = "STUDENT";

    private final StudentRepository studentRepository;
    private final ClassRepository classRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final PromotionRunRepository runRepository;
    private final PromotionRunStudentRepository runStudentRepository;
    private final EnrollmentLedger enrollmentLedger;
    private final SchoolFacade schoolFacade;
    private final IamFacade iamFacade;

    PromotionFacadeImpl(StudentRepository studentRepository, ClassRepository classRepository,
                        EnrollmentRepository enrollmentRepository, PromotionRunRepository runRepository,
                        PromotionRunStudentRepository runStudentRepository, EnrollmentLedger enrollmentLedger,
                        SchoolFacade schoolFacade, IamFacade iamFacade) {
        this.studentRepository = studentRepository;
        this.classRepository = classRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.runRepository = runRepository;
        this.runStudentRepository = runStudentRepository;
        this.enrollmentLedger = enrollmentLedger;
        this.schoolFacade = schoolFacade;
        this.iamFacade = iamFacade;
    }

    // ---- تعیین سال تحصیلی سوابق ----

    @Override
    public UnattributedSummary unattributedSummary(Long schoolId) {
        String current = enrollmentLedger.currentYear(schoolId).map(AcademicYearInfo::code).orElse(null);
        return new UnattributedSummary(current, classRepository.countBySchoolIdAndAcademicYearIsNull(schoolId),
                studentRepository.countWithoutEnrollment(schoolId));
    }

    @Override
    @Transactional
    public AttributionResult attributeExistingData(Long schoolId, String academicYear) {
        AcademicYearInfo current = currentOrThrow(schoolId);
        AcademicYearInfo year = listedYear(academicYear);
        if (year.startYear() > current.startYear()) {
            throw new AcademicException(new AcademicError.InvalidRollover(
                    "برای کلاس‌ها و ثبت‌نام‌های قبلی، سال تحصیلی جاری مدرسه («" + current.code() + "») یا یکی از سال‌های قبل را انتخاب کنید."));
        }

        List<ClassEntity> classes = classRepository.findBySchoolId(schoolId);
        int classCount = 0;
        for (ClassEntity c : classes) {
            if (c.getAcademicYear() == null) {
                c.setAcademicYear(year.code());
                classRepository.save(c);
                classCount++;
            }
        }
        Map<Long, ClassEntity> classesById = classes.stream().collect(Collectors.toMap(ClassEntity::getId, Function.identity()));

        int studentCount = 0;
        for (StudentEntity student : studentRepository.findWithoutEnrollment(schoolId)) {
            ClassEntity c = student.getClassId() == null ? null : classesById.get(student.getClassId());
            if (c == null) {
                continue;
            }
            // اگر سال تحصیلی کلاس مشخص باشد، ثبت‌نام دانش‌آموز در همان سال ثبت می‌شود.
            String rowYear = c.getAcademicYear() != null ? c.getAcademicYear() : year.code();
            enrollmentRepository.save(new EnrollmentEntity(schoolId, student.getId(), rowYear, c.getId(),
                    c.getGradeLevel(), EnrollmentEntity.Status.ENROLLED, null));
            studentCount++;
        }
        return new AttributionResult(year.code(), classCount, studentCount);
    }

    // ---- ارتقا ----

    @Override
    public List<PlanItem> preview(Long schoolId, String fromYear) {
        AcademicYearInfo current = currentOrThrow(schoolId);
        AcademicYearInfo from = requireEarlier(fromYear, current);
        int maxGrade = maxGrade(schoolId);
        return candidates(schoolId, from, current).stream()
                .map(c -> new PlanItem(c.student().getId(), c.student().getUserId(), c.row().getClassId(),
                        c.row().getGradeLevel(), defaultOutcome(c.row().getGradeLevel(), maxGrade)))
                .toList();
    }

    @Override
    @Transactional
    public RunInfo run(Long schoolId, String fromYear, Map<Long, PromotionOutcome> decisions) {
        AcademicYearInfo current = currentOrThrow(schoolId);
        AcademicYearInfo from = requireEarlier(fromYear, current);
        List<Candidate> candidates = candidates(schoolId, from, current);
        if (candidates.isEmpty()) {
            throw new AcademicException(new AcademicError.InvalidRollover(
                    "دانش‌آموزی برای ارتقا از سال تحصیلی «" + from.code() + "» باقی نمانده است."));
        }
        return execute(schoolId, from, current, candidates, decisions == null ? Map.of() : decisions,
                PromotionRunEntity.Mode.MANUAL);
    }

    @Override
    @Transactional
    public Optional<RunInfo> runAutomatic(Long schoolId, String fromYear) {
        if (!schoolFacade.isAutoPromotion(new SchoolId(schoolId))) {
            return Optional.empty();
        }
        Optional<AcademicYearInfo> current = enrollmentLedger.currentYear(schoolId);
        Optional<AcademicYearInfo> from = schoolFacade.listAcademicYears().stream()
                .filter(y -> y.code().equals(AcademicYearCodes.canonical(fromYear)))
                .findFirst();
        if (current.isEmpty() || from.isEmpty() || from.get().startYear() >= current.get().startYear()) {
            return Optional.empty();
        }
        List<Candidate> candidates = candidates(schoolId, from.get(), current.get());
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(execute(schoolId, from.get(), current.get(), candidates, Map.of(),
                PromotionRunEntity.Mode.AUTO));
    }

    private RunInfo execute(Long schoolId, AcademicYearInfo from, AcademicYearInfo current, List<Candidate> candidates,
                            Map<Long, PromotionOutcome> decisions, PromotionRunEntity.Mode mode) {
        int maxGrade = maxGrade(schoolId);
        Set<Long> candidateIds = candidates.stream().map(c -> c.student().getId()).collect(Collectors.toSet());
        for (Long decided : decisions.keySet()) {
            if (!candidateIds.contains(decided)) {
                throw new AcademicException(new AcademicError.InvalidRollover(
                        "دانش‌آموز با شناسهٔ " + decided + " در فهرست دانش‌آموزان واجد شرایط ارتقا از سال تحصیلی «" + from.code() + "» نیست."));
            }
        }
        // پیش از ثبت هر تغییری، نتیجهٔ همهٔ دانش‌آموزان بررسی می‌شود.
        Map<Long, PromotionOutcome> outcomes = new HashMap<>();
        for (Candidate c : candidates) {
            int level = c.row().getGradeLevel();
            PromotionOutcome outcome = decisions.getOrDefault(c.student().getId(), defaultOutcome(level, maxGrade));
            if (outcome == PromotionOutcome.PROMOTE && level >= maxGrade) {
                throw new AcademicException(new AcademicError.InvalidRollover(
                        "دانش‌آموز با شناسهٔ " + c.student().getId() + " در آخرین پایهٔ مدرسه است. «فارغ‌التحصیل» یا «تکرار پایه» را انتخاب کنید."));
            }
            if (outcome == PromotionOutcome.GRADUATE && level < maxGrade) {
                throw new AcademicException(new AcademicError.InvalidRollover(
                        "دانش‌آموز با شناسهٔ " + c.student().getId() + " هنوز به آخرین پایهٔ مدرسه نرسیده است. «ارتقا به پایهٔ بعد» یا «تکرار پایه» را انتخاب کنید."));
            }
            outcomes.put(c.student().getId(), outcome);
        }

        PromotionRunEntity run = runRepository.save(new PromotionRunEntity(
                schoolId, from.code(), current.code(), mode, currentActorOrNull()));
        Map<PromotionOutcome, Integer> counts = new EnumMap<>(PromotionOutcome.class);
        for (Candidate c : candidates) {
            StudentEntity student = c.student();
            PromotionOutcome outcome = outcomes.get(student.getId());
            boolean deactivated = false;
            switch (outcome) {
                case PROMOTE, REPEAT -> {
                    int target = c.row().getGradeLevel() + (outcome == PromotionOutcome.PROMOTE ? 1 : 0);
                    enrollmentRepository.save(new EnrollmentEntity(schoolId, student.getId(), current.code(), null,
                            target, EnrollmentEntity.Status.PENDING, run.getId()));
                }
                case GRADUATE -> {
                }
                case LEAVE -> deactivated = setStudentMembershipsActive(schoolId, student.getUserId(), false);
            }
            runStudentRepository.save(new PromotionRunStudentEntity(run.getId(), student.getId(), outcome,
                    student.getStatus(), student.getClassId(), deactivated));
            student.setClassId(null);
            student.setStatus(switch (outcome) {
                case PROMOTE, REPEAT -> StudentStatus.PENDING;
                case GRADUATE -> StudentStatus.GRADUATED;
                case LEAVE -> StudentStatus.LEFT;
            });
            studentRepository.save(student);
            counts.merge(outcome, 1, Integer::sum);
        }
        // در این مرحله هنوز کلاس مقصد دانش‌آموزان تعیین نشده است و می‌توان ارتقا را لغو کرد.
        return toRunInfo(run, counts, true);
    }

    @Override
    public List<RunInfo> listRuns(Long schoolId) {
        List<PromotionRunEntity> runs = runRepository.findBySchoolIdOrderByIdDesc(schoolId);
        Long latestActive = runs.stream().filter(r -> r.getUndoneAt() == null).map(PromotionRunEntity::getId)
                .findFirst().orElse(null);
        return runs.stream()
                .map(r -> toRunInfo(r, countsOf(r.getId()),
                        r.getUndoneAt() == null && r.getId().equals(latestActive) && !anyPlaced(r.getId())))
                .toList();
    }

    @Override
    @Transactional
    public void undo(Long schoolId, Long runId) {
        PromotionRunEntity run = runRepository.findById(runId)
                .filter(r -> r.getSchoolId().equals(schoolId))
                .orElseThrow(() -> new AcademicException(new AcademicError.PromotionRunNotFound(runId)));
        if (run.getUndoneAt() != null) {
            throw new AcademicException(new AcademicError.PromotionRunNotUndoable(runId,
                    "این نوبت ارتقا قبلاً لغو شده است."));
        }
        if (runRepository.existsBySchoolIdAndIdGreaterThanAndUndoneAtIsNull(schoolId, runId)) {
            throw new AcademicException(new AcademicError.PromotionRunNotUndoable(runId,
                    "پس از این نوبت، ارتقای دیگری انجام شده است. ابتدا آخرین نوبت ارتقا را لغو کنید."));
        }
        if (anyPlaced(runId)) {
            throw new AcademicException(new AcademicError.PromotionRunNotUndoable(runId,
                    "کلاس مقصد دست‌کم یکی از دانش‌آموزان تعیین شده است و دیگر نمی‌توان این نوبت ارتقا را لغو کرد. "
                            + "برای تغییر کلاس، در صفحهٔ «دانش‌آموزان» همان ایمیل را وارد کنید، کلاس درست را انتخاب کنید و «ثبت‌نام» را بزنید."));
        }
        for (PromotionRunStudentEntity rs : runStudentRepository.findByRunId(runId)) {
            studentRepository.findById(rs.getStudentId()).ifPresent(student -> {
                student.setStatus(rs.getPreviousStatus());
                student.setClassId(rs.getPreviousClassId());
                studentRepository.save(student);
                if (rs.isMembershipDeactivated()) {
                    setStudentMembershipsActive(schoolId, student.getUserId(), true);
                }
            });
        }
        enrollmentRepository.deleteAll(enrollmentRepository.findByPromotionRunId(runId));
        run.setUndoneAt(Instant.now());
        runRepository.save(run);
    }

    @Override
    @Transactional
    public void changeOutcome(Long schoolId, Long studentId, PromotionOutcome outcome) {
        if (outcome != PromotionOutcome.REPEAT && outcome != PromotionOutcome.PROMOTE) {
            throw new AcademicException(new AcademicError.InvalidRollover(
                    "برای تغییر نتیجهٔ ارتقا، «تکرار پایه» یا «ارتقا به پایهٔ بعد» را انتخاب کنید."));
        }
        AcademicYearInfo current = currentOrThrow(schoolId);
        PromotionRunEntity run = runRepository
                .findFirstBySchoolIdAndToYearAndUndoneAtIsNullOrderByIdDesc(schoolId, current.code())
                .orElseThrow(() -> new AcademicException(new AcademicError.InvalidRollover(
                        "برای سال تحصیلی جاری، هیچ نوبت ارتقایی برای ویرایش وجود ندارد.")));
        PromotionRunStudentEntity runStudent = runStudentRepository.findByRunIdAndStudentId(run.getId(), studentId)
                .orElseThrow(() -> new AcademicException(new AcademicError.InvalidRollover(
                        "دانش‌آموز با شناسهٔ " + studentId + " در فهرست آخرین نوبت ارتقای سال تحصیلی جاری نیست.")));
        StudentEntity student = studentRepository.findById(studentId)
                .filter(s -> s.getSchoolId().equals(schoolId))
                .orElseThrow(() -> new AcademicException(new AcademicError.StudentNotFound(studentId)));
        if (student.getStatus() != StudentStatus.PENDING && student.getStatus() != StudentStatus.GRADUATED) {
            throw new AcademicException(new AcademicError.InvalidRollover(
                    "تغییر نتیجهٔ ارتقا فقط برای دانش‌آموزان منتظر تعیین کلاس یا فارغ‌التحصیل امکان دارد. "
                            + "اگر دانش‌آموز کلاس دارد، در صفحهٔ «دانش‌آموزان» همان ایمیل را وارد کنید، کلاس درست را انتخاب کنید و «ثبت‌نام» را بزنید."));
        }
        EnrollmentEntity fromRow = enrollmentRepository.findByStudentIdAndAcademicYear(studentId, run.getFromYear())
                .orElseThrow(() -> new AcademicException(new AcademicError.InvalidRollover(
                        "برای دانش‌آموز با شناسهٔ " + studentId + " در سال تحصیلی «" + run.getFromYear() + "» سابقهٔ ثبت‌نام پیدا نشد.")));
        int level = fromRow.getGradeLevel();
        if (outcome == PromotionOutcome.PROMOTE && level >= maxGrade(schoolId)) {
            throw new AcademicException(new AcademicError.InvalidRollover(
                    "این دانش‌آموز در آخرین پایهٔ مدرسه است و نمی‌تواند به پایهٔ بالاتر برود."));
        }
        int target = level + (outcome == PromotionOutcome.PROMOTE ? 1 : 0);
        EnrollmentEntity row = enrollmentRepository.findByStudentIdAndAcademicYear(studentId, current.code())
                .orElseGet(() -> new EnrollmentEntity(schoolId, studentId, current.code(), null, target,
                        EnrollmentEntity.Status.PENDING, run.getId()));
        row.setGradeLevel(target);
        enrollmentRepository.save(row);
        student.setStatus(StudentStatus.PENDING);
        studentRepository.save(student);
        runStudent.setOutcome(outcome);
        runStudentRepository.save(runStudent);
    }

    // ---- تعیین کلاس مقصد ----

    @Override
    public List<PendingStudent> listPending(Long schoolId) {
        Optional<AcademicYearInfo> current = enrollmentLedger.currentYear(schoolId);
        if (current.isEmpty()) {
            return List.of();
        }
        return enrollmentRepository.findBySchoolIdAndAcademicYearAndStatus(
                        schoolId, current.get().code(), EnrollmentEntity.Status.PENDING).stream()
                .map(row -> studentRepository.findById(row.getStudentId())
                        .map(s -> new PendingStudent(s.getId(), s.getUserId(), row.getGradeLevel(),
                                previousLevel(s.getId(), current.get().code()))))
                .flatMap(Optional::stream)
                .toList();
    }

    @Override
    public List<PendingStudent> listGraduates(Long schoolId) {
        Optional<AcademicYearInfo> current = enrollmentLedger.currentYear(schoolId);
        if (current.isEmpty()) {
            return List.of();
        }
        return runRepository.findFirstBySchoolIdAndToYearAndUndoneAtIsNullOrderByIdDesc(schoolId, current.get().code())
                .map(run -> runStudentRepository.findByRunId(run.getId()).stream()
                        .filter(rs -> rs.getOutcome() == PromotionOutcome.GRADUATE)
                        .map(rs -> studentRepository.findById(rs.getStudentId())
                                .filter(s -> s.getStatus() == StudentStatus.GRADUATED)
                                .map(s -> {
                                    Integer level = previousLevel(s.getId(), current.get().code());
                                    return new PendingStudent(s.getId(), s.getUserId(), level == null ? 0 : level, level);
                                }))
                        .flatMap(Optional::stream)
                        .toList())
                .orElse(List.of());
    }

    /** پایهٔ دانش‌آموز در آخرین ثبت‌نام پیش از سال تحصیلی جاری. */
    private Integer previousLevel(Long studentId, String currentYear) {
        return enrollmentRepository.findByStudentIdIn(List.of(studentId)).stream()
                .filter(r -> r.getAcademicYear().compareTo(currentYear) < 0)
                .max(java.util.Comparator.comparing(EnrollmentEntity::getAcademicYear))
                .map(EnrollmentEntity::getGradeLevel)
                .orElse(null);
    }

    @Override
    @Transactional
    public int place(Long schoolId, List<Placement> placements) {
        AcademicYearInfo current = currentOrThrow(schoolId);
        int placed = 0;
        for (Placement placement : placements) {
            StudentEntity student = studentRepository.findById(placement.studentId())
                    .filter(s -> s.getSchoolId().equals(schoolId))
                    .orElseThrow(() -> new AcademicException(new AcademicError.StudentNotFound(placement.studentId())));
            if (student.getStatus() != StudentStatus.PENDING) {
                throw new AcademicException(new AcademicError.InvalidRollover(
                        "تعیین کلاس مقصد فقط برای دانش‌آموزان منتظر تعیین کلاس امکان دارد. دانش‌آموز با شناسهٔ " + student.getId() + " در این فهرست نیست."));
            }
            ClassEntity classEntity = classRepository.findById(placement.classId())
                    .filter(c -> c.getSchoolId().equals(schoolId))
                    .orElseThrow(() -> new AcademicException(new AcademicError.ClassNotFound(placement.classId())));
            enrollmentLedger.place(student, classEntity, current.code(), placement.track());
            placed++;
        }
        return placed;
    }

    // ---- توابع کمکی ----

    /** دانش‌آموزان فعالی که در سال مبدأ ثبت‌نام کرده‌اند و هنوز برای سال جاری سابقهٔ ثبت‌نام ندارند. */
    private List<Candidate> candidates(Long schoolId, AcademicYearInfo from, AcademicYearInfo current) {
        Set<Long> alreadyInCurrent = new HashSet<>();
        enrollmentRepository.findBySchoolIdAndAcademicYear(schoolId, current.code())
                .forEach(r -> alreadyInCurrent.add(r.getStudentId()));
        List<EnrollmentEntity> rows = enrollmentRepository.findBySchoolIdAndAcademicYearAndStatus(
                schoolId, from.code(), EnrollmentEntity.Status.ENROLLED).stream()
                .filter(r -> !alreadyInCurrent.contains(r.getStudentId()))
                .toList();
        Map<Long, StudentEntity> students = studentRepository.findAllById(
                        rows.stream().map(EnrollmentEntity::getStudentId).toList()).stream()
                .collect(Collectors.toMap(StudentEntity::getId, Function.identity()));
        return rows.stream()
                .filter(r -> students.containsKey(r.getStudentId())
                        && students.get(r.getStudentId()).getStatus() == StudentStatus.ACTIVE)
                .map(r -> new Candidate(students.get(r.getStudentId()), r))
                .sorted(java.util.Comparator.comparing(c -> c.student().getId()))
                .toList();
    }

    private record Candidate(StudentEntity student, EnrollmentEntity row) {
    }

    private static PromotionOutcome defaultOutcome(int gradeLevel, int maxGrade) {
        return gradeLevel >= maxGrade ? PromotionOutcome.GRADUATE : PromotionOutcome.PROMOTE;
    }

    /** آخرین پایه بر اساس مقطع تحصیلی مدرسه تعیین می‌شود. */
    private int maxGrade(Long schoolId) {
        return schoolFacade.findSchool(new SchoolId(schoolId))
                .orElseThrow(() -> new AcademicException(new AcademicError.SchoolNotFound(schoolId)))
                .level().maxGrade();
    }

    private AcademicYearInfo currentOrThrow(Long schoolId) {
        return enrollmentLedger.currentYear(schoolId)
                .orElseThrow(() -> new AcademicException(new AcademicError.YearNotChosen(schoolId)));
    }

    private AcademicYearInfo listedYear(String academicYear) {
        String code = AcademicYearCodes.canonical(academicYear);
        return schoolFacade.listAcademicYears().stream()
                .filter(y -> y.code().equals(code))
                .findFirst()
                .orElseThrow(() -> new AcademicException(new AcademicError.InvalidAcademicYear(academicYear)));
    }

    private AcademicYearInfo requireEarlier(String fromYear, AcademicYearInfo current) {
        AcademicYearInfo from = listedYear(fromYear);
        if (from.startYear() >= current.startYear()) {
            throw new AcademicException(new AcademicError.InvalidRollover(
                    "سال تحصیلی «" + from.code() + "» برای شروع ارتقا معتبر نیست. سالی پیش از سال تحصیلی جاری («" + current.code() + "») را انتخاب کنید."));
        }
        return from;
    }

    /** @return آیا وضعیت دست‌کم یکی از عضویت‌های دانش‌آموزی تغییر کرده است؟ */
    private boolean setStudentMembershipsActive(Long schoolId, Long userId, boolean active) {
        boolean changed = false;
        for (IamFacade.MembershipInfo m : iamFacade.findMembershipsByUser(new IamFacade.UserId(userId))) {
            if (schoolId.equals(m.schoolId()) && STUDENT_ROLE.equals(m.roleCode()) && m.active() != active) {
                iamFacade.setMembershipActive(schoolId, m.membershipId(), active);
                changed = true;
            }
        }
        return changed;
    }

    private boolean anyPlaced(Long runId) {
        return enrollmentRepository.findByPromotionRunId(runId).stream()
                .anyMatch(r -> r.getStatus() == EnrollmentEntity.Status.ENROLLED);
    }

    private Map<PromotionOutcome, Integer> countsOf(Long runId) {
        Map<PromotionOutcome, Integer> counts = new EnumMap<>(PromotionOutcome.class);
        runStudentRepository.findByRunId(runId).forEach(rs -> counts.merge(rs.getOutcome(), 1, Integer::sum));
        return counts;
    }

    private static RunInfo toRunInfo(PromotionRunEntity run, Map<PromotionOutcome, Integer> counts, boolean undoable) {
        return new RunInfo(run.getId(), run.getFromYear(), run.getToYear(), run.getMode().name(), run.getCreatedAt(),
                run.getUndoneAt(), counts, undoable);
    }

    private Long currentActorOrNull() {
        try {
            return iamFacade.currentUserId().value();
        } catch (IamException e) {
            return null;
        }
    }
}
