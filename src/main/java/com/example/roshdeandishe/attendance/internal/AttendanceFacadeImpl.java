package com.example.roshdeandishe.attendance.internal;

import com.example.roshdeandishe.academic.AcademicFacade;
import com.example.roshdeandishe.academic.AcademicFacade.ClassInfo;
import com.example.roshdeandishe.academic.AcademicFacade.StudentInfo;
import com.example.roshdeandishe.academic.TimetableFacade;
import com.example.roshdeandishe.attendance.AbsenceRecordedEvent;
import com.example.roshdeandishe.attendance.AttendanceFacade;
import com.example.roshdeandishe.attendance.AttendanceStatus;
import com.example.roshdeandishe.attendance.ExcuseStatus;
import com.example.roshdeandishe.attendance.shared.AttendanceError;
import com.example.roshdeandishe.attendance.shared.AttendanceException;
import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.school.SchoolFacade;
import com.example.roshdeandishe.school.SchoolFacade.CalendarEntryInfo;
import com.example.roshdeandishe.school.SchoolFacade.CalendarKind;
import com.example.roshdeandishe.school.SchoolFacade.PlatformHolidayInfo;
import com.example.roshdeandishe.school.SchoolFacade.SchoolId;
import com.example.roshdeandishe.school.SchoolFacade.SchoolInfo;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
class AttendanceFacadeImpl implements AttendanceFacade {

    private static final int LOCK_NAMESPACE = 7501;
    private static final int MAX_NOTE_LENGTH = 255;

    private final RollRepository rollRepository;
    private final MarkRepository markRepository;
    private final RollStudentRepository rollStudentRepository;
    private final ExcuseRepository excuseRepository;
    private final AcademicFacade academicFacade;
    private final TimetableFacade timetableFacade;
    private final SchoolFacade schoolFacade;
    private final IamFacade iamFacade;
    private final ApplicationEventPublisher eventPublisher;

    AttendanceFacadeImpl(
            RollRepository rollRepository,
            MarkRepository markRepository,
            RollStudentRepository rollStudentRepository,
            ExcuseRepository excuseRepository,
            AcademicFacade academicFacade,
            TimetableFacade timetableFacade,
            SchoolFacade schoolFacade,
            IamFacade iamFacade,
            ApplicationEventPublisher eventPublisher
    ) {
        this.rollRepository = rollRepository;
        this.markRepository = markRepository;
        this.rollStudentRepository = rollStudentRepository;
        this.excuseRepository = excuseRepository;
        this.academicFacade = academicFacade;
        this.timetableFacade = timetableFacade;
        this.schoolFacade = schoolFacade;
        this.iamFacade = iamFacade;
        this.eventPublisher = eventPublisher;
    }

    // ---- ثبت ----

    @Override
    @Transactional
    public ClassDay saveRoll(Long schoolId, Long classId, LocalDate day, Long actorUserId, List<MarkInput> marks) {
        SchoolInfo school = requireSchool(schoolId);
        ClassInfo cls = requireClass(schoolId, classId);
        requireCurrentYear(schoolId, cls);
        String dayProblem = AttendanceRules.recordDayProblem(
                school.weekStart(), day, today(school), day != null && schoolFacade.isClosedDay(school.id(), day));
        if (dayProblem != null) {
            throw new AttendanceException(new AttendanceError.InvalidAttendanceDay(day, dayProblem));
        }
        List<MarkInput> clean = validateMarks(marks);

        // قفل پیش از هر خواندنی که در «غیبتِ تازه» یا فهرستِ ذخیره‌شده اثر دارد: دو ذخیره‌ی هم‌زمانِ همین
        // (کلاس، روز) پشت سر هم می‌شوند، پس دومی مُهرهای اولی را به‌عنوان «قبلی» می‌بیند و رویدادِ تکراری نمی‌رود.
        rollRepository.lockClassDay(LOCK_NAMESPACE, Objects.hash(classId, day));

        // عضوِ کلاس: فهرستِ کلاس، یا کسی که همین حالا هم در همین (کلاس، روز) مُهر دارد (ذخیره‌ی دوباره‌ی
        // یک روزِ دارای دانش‌آموزِ ارتقایافته/ترک‌کرده idempotent می‌ماند)
        Set<Long> liveRoster = new LinkedHashSet<>();
        academicFacade.listStudentsByClass(schoolId, List.of(classId)).getOrDefault(classId, List.of())
                .forEach(s -> liveRoster.add(s.id().value()));
        Set<Long> allowed = new HashSet<>(liveRoster);
        Set<Long> previouslyAbsent = new HashSet<>();
        markRepository.findByClassIdAndDay(classId, day).forEach(m -> {
            allowed.add(m.getStudentId());
            if (m.getStatus() == AttendanceStatus.ABSENT) {
                previouslyAbsent.add(m.getStudentId());
            }
        });
        for (MarkInput mark : clean) {
            if (!allowed.contains(mark.studentId())) {
                throw new AttendanceException(new AttendanceError.StudentNotInClass(mark.studentId(), classId));
            }
        }

        markRepository.deleteByClassAndDay(classId, day);
        // فهرستِ همین لحظه جایگزینِ فهرستِ قبلیِ roll می‌شود؛ مُهردارِ این ذخیره همیشه در آن هست
        Set<Long> snapshot = new LinkedHashSet<>(liveRoster);
        clean.forEach(m -> snapshot.add(m.studentId()));
        rollStudentRepository.deleteByClassAndDay(classId, day);
        rollStudentRepository.saveAll(snapshot.stream()
                .map(studentId -> new RollStudentEntity(schoolId, classId, day, studentId))
                .toList());
        Instant now = Instant.now();
        RollEntity roll = rollRepository.findByClassIdAndDay(classId, day)
                .orElseGet(() -> new RollEntity(schoolId, classId, day, actorUserId, now));
        roll.setTakenByUserId(actorUserId);
        roll.setTakenAt(now);
        roll.setRosterCaptured(true);
        rollRepository.save(roll);

        // عذرها با جایگزینیِ مُهرها نه گم می‌شوند و نه یتیم: عذرِ PENDINGِ دانش‌آموزی که دیگر غایب نیست حذف
        // می‌شود (APPROVED/REJECTED به‌عنوان تاریخچه می‌ماند ولی نادیده است) و غیبتِ دارای عذرِ APPROVED
        // «موجه» می‌ماند، حتی اگر ورودی excused=false بگوید (عذرِ تأییدشده بر پرچمِ ورودی می‌چربد).
        Set<Long> absentNow = clean.stream().filter(m -> m.status() == AttendanceStatus.ABSENT)
                .map(MarkInput::studentId).collect(Collectors.toSet());
        Set<Long> approved = new HashSet<>();
        List<ExcuseEntity> orphaned = new ArrayList<>();
        for (ExcuseEntity excuse : excuseRepository.findByClassIdAndDay(classId, day)) {
            boolean stillAbsent = absentNow.contains(excuse.getStudentId());
            if (stillAbsent && excuse.getStatus() == ExcuseStatus.APPROVED) {
                approved.add(excuse.getStudentId());
            } else if (!stillAbsent && excuse.getStatus() == ExcuseStatus.PENDING) {
                orphaned.add(excuse);
            }
        }
        if (!orphaned.isEmpty()) {
            excuseRepository.deleteAll(orphaned);
        }

        markRepository.saveAll(clean.stream()
                .map(m -> new MarkEntity(schoolId, classId, day, m.studentId(), m.status(),
                        m.excused() || approved.contains(m.studentId()), m.note(), actorUserId, now))
                .toList());

        // پس از موفقیت (Modulith listenerها بعد از commit اجرا می‌شوند): فقط برای غیبتِ تازه
        for (Long studentId : AttendanceRules.newlyAbsent(previouslyAbsent, clean)) {
            eventPublisher.publishEvent(new AbsenceRecordedEvent(schoolId, classId, studentId, day, actorUserId, now));
        }
        return getClassDay(schoolId, classId, day);
    }

    private static List<MarkInput> validateMarks(List<MarkInput> marks) {
        if (marks == null) {
            throw new AttendanceException(new AttendanceError.InvalidMark(
                    "فهرست دانش‌آموزان غایب یا دارای تأخیر را در فیلد marks بفرستید. اگر همه حاضرند، فهرست خالی بفرستید."));
        }
        Set<Long> seen = new HashSet<>();
        List<MarkInput> clean = new ArrayList<>();
        for (MarkInput mark : marks) {
            if (mark == null || mark.studentId() == null) {
                throw new AttendanceException(new AttendanceError.InvalidMark("شناسهٔ دانش‌آموز را ارسال کنید."));
            }
            if (mark.status() == null) {
                throw new AttendanceException(new AttendanceError.InvalidMark(
                        "وضعیت دانش‌آموز " + mark.studentId() + " باید ABSENT (غایب) یا LATE (با تأخیر) باشد. دانش‌آموزان حاضر را در فهرست نیاورید."));
            }
            if (!seen.add(mark.studentId())) {
                throw new AttendanceException(new AttendanceError.InvalidMark(
                        "دانش‌آموز " + mark.studentId() + " بیش از یک بار در فهرست آمده است."));
            }
            String note = mark.note() == null ? null : mark.note().strip();
            if (note != null && note.isEmpty()) {
                note = null;
            }
            if (note != null && note.length() > MAX_NOTE_LENGTH) {
                throw new AttendanceException(new AttendanceError.InvalidMark(
                        "یادداشت حضور و غیاب می‌تواند حداکثر " + MAX_NOTE_LENGTH + " نویسه داشته باشد."));
            }
            // «موجه» فقط برای غیبت معنا دارد
            clean.add(new MarkInput(mark.studentId(), mark.status(),
                    mark.status() == AttendanceStatus.ABSENT && mark.excused(), note));
        }
        return clean;
    }

    // ---- خواندن: یک کلاس ----

    @Override
    public ClassDay getClassDay(Long schoolId, Long classId, LocalDate day) {
        SchoolInfo school = requireSchool(schoolId);
        ClassInfo cls = requireClass(schoolId, classId);
        if (day == null) {
            throw new AttendanceException(new AttendanceError.InvalidAttendanceDay(null, "تاریخ را مشخص کنید."));
        }
        RollEntity roll = rollRepository.findByClassIdAndDay(classId, day).orElse(null);
        boolean taken = roll != null;
        List<MarkEntity> marks = markRepository.findByClassIdAndDay(classId, day);
        Map<Long, MarkEntity> markByStudent = marks.stream()
                .collect(Collectors.toMap(MarkEntity::getStudentId, Function.identity(), (a, b) -> a));
        // روزِ ثبت‌نشده یا rollِ قدیمیِ بدونِ فهرست: فهرستِ زنده‌ی کلاس.
        Set<Long> snapshot = taken
                ? rollStudentRepository.findByClassIdAndDay(classId, day).stream()
                        .map(RollStudentEntity::getStudentId).collect(Collectors.toSet())
                : Set.of();
        List<StudentInfo> students = membersOf(schoolId,
                academicFacade.listStudentsByClass(schoolId, List.of(classId)).getOrDefault(classId, List.of()),
                taken && roll.hasRosterSnapshot(snapshot), snapshot, marks);
        Map<Long, String> names = namesByUser(schoolId);

        List<StudentMark> rows = new ArrayList<>();
        for (StudentInfo student : students) {
            MarkEntity mark = markByStudent.get(student.id().value());
            rows.add(new StudentMark(student.id().value(), names.get(student.userId()),
                    mark == null ? null : mark.getStatus(), mark != null && mark.isExcused(),
                    mark == null ? null : mark.getNote()));
        }
        rows.sort(Comparator.comparing(StudentMark::studentName, Comparator.nullsLast(Comparator.<String>naturalOrder())));
        boolean recordable = AttendanceRules.recordDayProblem(
                school.weekStart(), day, today(school), schoolFacade.isClosedDay(school.id(), day)) == null;
        return new ClassDay(classId, cls.name(), day, taken, recordable, rows);
    }

    // ---- خواندن: مدرسه ----

    @Override
    public List<ClassAbsentees> absenteesForDay(Long schoolId, LocalDate day) {
        SchoolInfo school = requireSchool(schoolId);
        requireDay(day);
        if (!isSchoolDay(school, day)) {
            return List.of();
        }
        Map<Long, String> names = namesByUser(schoolId);
        List<ClassAbsentees> result = new ArrayList<>();
        for (DayClass dc : loadDay(schoolId, day)) {
            Map<Long, StudentInfo> studentById = dc.students().stream()
                    .collect(Collectors.toMap(s -> s.id().value(), Function.identity(), (a, b) -> a));
            List<Absentee> absentees = new ArrayList<>();
            int absent = 0;
            int late = 0;
            int excused = 0;
            for (MarkEntity mark : dc.marks()) {
                StudentInfo student = studentById.get(mark.getStudentId());
                if (student == null) {
                    continue;
                }
                if (mark.getStatus() == AttendanceStatus.ABSENT) {
                    absent++;
                    if (mark.isExcused()) {
                        excused++;
                    }
                } else {
                    late++;
                }
                absentees.add(new Absentee(mark.getStudentId(), names.get(student.userId()), mark.getStatus(),
                        mark.isExcused(), mark.getNote()));
            }
            absentees.sort(Comparator.comparing(Absentee::studentName, Comparator.nullsLast(Comparator.<String>naturalOrder())));
            result.add(new ClassAbsentees(dc.cls().id().value(), dc.cls().name(), dc.taken(),
                    dc.students().size(), absent, late, excused, absentees));
        }
        result.sort(Comparator.comparing(ClassAbsentees::className, Comparator.nullsLast(Comparator.<String>naturalOrder())));
        return result;
    }

    @Override
    public DaySummary summaryForDay(Long schoolId, LocalDate day) {
        SchoolInfo school = requireSchool(schoolId);
        requireDay(day);
        if (!isSchoolDay(school, day)) {
            return AttendanceMath.summarize(day, false, List.of());
        }
        List<AttendanceMath.ClassTally> tallies = new ArrayList<>();
        for (DayClass dc : loadDay(schoolId, day)) {
            int absent = 0;
            int excused = 0;
            for (MarkEntity mark : dc.marks()) {
                if (mark.getStatus() == AttendanceStatus.ABSENT) {
                    absent++;
                    if (mark.isExcused()) {
                        excused++;
                    }
                }
            }
            tallies.add(new AttendanceMath.ClassTally(dc.taken(), dc.students().size(), absent, excused));
        }
        return AttendanceMath.summarize(day, true, tallies);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<DaySummary> dashboardTrend(Long schoolId) {
        SchoolInfo school = requireSchool(schoolId);
        return schoolFacade.findCurrentAcademicYear(school.id())
                .map(year -> dashboardTrend(school, year, today(school)))
                .orElseGet(List::of);
    }

    private record RollKey(Long classId, LocalDate day) {

        static RollKey of(RollEntity roll) {
            return new RollKey(roll.getClassId(), roll.getDay());
        }
    }

    private List<DaySummary> dashboardTrend(SchoolInfo school, SchoolFacade.AcademicYearInfo year, LocalDate today) {
        LocalDate windowStart = today.minusDays(29);
        LocalDate from = windowStart.isBefore(year.startDate()) ? year.startDate() : windowStart;
        LocalDate to = today.isBefore(year.endDate()) ? today : year.endDate();
        if (from.isAfter(to)) {
            return List.of();
        }
        Long schoolId = school.id().value();
        Map<Long, ClassInfo> classes = academicFacade.listClasses(schoolId, year.code()).stream()
                .collect(Collectors.toMap(cls -> cls.id().value(), Function.identity()));
        List<RollEntity> recorded = rollRepository.findBySchoolIdAndDayBetween(schoolId, from, to).stream()
                .filter(roll -> classes.containsKey(roll.getClassId()))
                .toList();
        Map<LocalDate, Set<Long>> recordedClasses = recorded.stream()
                .collect(Collectors.groupingBy(RollEntity::getDay,
                        Collectors.mapping(RollEntity::getClassId, Collectors.toSet())));
        Map<RollKey, Set<Long>> snapshots = rollStudentRepository.findBySchoolIdAndDayBetween(schoolId, from, to)
                .stream().collect(Collectors.groupingBy(row -> new RollKey(row.getClassId(), row.getDay()),
                        Collectors.mapping(RollStudentEntity::getStudentId, Collectors.toSet())));
        Map<RollKey, List<MarkEntity>> marks = markRepository.findBySchoolIdAndDayBetween(schoolId, from, to)
                .stream().collect(Collectors.groupingBy(mark -> new RollKey(mark.getClassId(), mark.getDay())));
        Set<Long> legacyClassIds = recorded.stream()
                .filter(roll -> !roll.hasRosterSnapshot(snapshots.getOrDefault(RollKey.of(roll), Set.of())))
                .map(RollEntity::getClassId).collect(Collectors.toSet());
        Map<Long, List<StudentInfo>> legacyRosters = legacyClassIds.isEmpty()
                ? Map.of() : academicFacade.listStudentsByClass(schoolId, legacyClassIds);
        Map<LocalDate, List<AttendanceMath.ClassTally>> tallies = new HashMap<>();
        for (RollEntity roll : recorded) {
            RollKey key = RollKey.of(roll);
            List<MarkEntity> classMarks = marks.getOrDefault(key, List.of());
            Set<Long> snapshot = snapshots.getOrDefault(key, Set.of());
            Set<Long> roster = new HashSet<>(snapshot);
            if (!roll.hasRosterSnapshot(snapshot)) {
                legacyRosters.getOrDefault(key.classId(), List.of())
                        .forEach(student -> roster.add(student.id().value()));
            }
            int absent = 0;
            int excused = 0;
            for (MarkEntity mark : classMarks) {
                roster.add(mark.getStudentId());
                if (mark.getStatus() == AttendanceStatus.ABSENT) {
                    absent++;
                    if (mark.isExcused()) {
                        excused++;
                    }
                }
            }
            tallies.computeIfAbsent(key.day(), ignored -> new ArrayList<>())
                    .add(new AttendanceMath.ClassTally(true, roster.size(), absent, excused));
        }
        Set<LocalDate> closedDays = schoolFacade.listPlatformHolidays(year.id()).stream()
                .map(PlatformHolidayInfo::day).collect(Collectors.toCollection(HashSet::new));
        schoolFacade.listCalendar(school.id(), from, to).stream()
                .filter(entry -> entry.kind() == CalendarKind.CLOSED).map(CalendarEntryInfo::day)
                .forEach(closedDays::add);
        ZoneId schoolZone = zoneOf(school);
        return from.datesUntil(to.plusDays(1)).map(day -> {
            boolean schoolDay = AttendanceRules.isSchoolDay(school.weekStart(), day, closedDays.contains(day));
            List<AttendanceMath.ClassTally> dayTallies = tallies.getOrDefault(day, List.of());
            DaySummary summary = AttendanceMath.summarize(day, schoolDay, dayTallies);
            Integer classesTotal = schoolDay
                    ? classesTotalOn(classes.values(), recordedClasses.getOrDefault(day, Set.of()),
                            day.plusDays(1).atStartOfDay(schoolZone).toInstant())
                    : Integer.valueOf(0);
            return new DaySummary(day, schoolDay, summary.absent(), summary.excusedAbsent(), summary.expected(),
                    summary.presentPercent(), summary.classesTaken(), classesTotal);
        }).toList();
    }

    private static Integer classesTotalOn(Collection<ClassInfo> classes, Set<Long> recorded, Instant dayEnd) {
        int total = 0;
        for (ClassInfo cls : classes) {
            if (recorded.contains(cls.id().value())
                    || (cls.firstKnownAt() != null && cls.firstKnownAt().isBefore(dayEnd))) {
                total++;
            } else if (!cls.creationTracked()) {
                return null;
            }
        }
        return total;
    }

    @Override
    public List<ReportRow> report(Long schoolId, LocalDate from, LocalDate to, Long classId, String nameFilter) {
        requireSchool(schoolId);
        requireRange(from, to);
        if (classId != null) {
            requireClass(schoolId, classId);
        }
        return studentRows(schoolId, loadRange(schoolId, from, to, classId), namesByUser(schoolId), nameFilter, null);
    }

    @Override
    public List<ClassReportRow> classReport(Long schoolId, LocalDate from, LocalDate to, Long classId) {
        requireSchool(schoolId);
        requireRange(from, to);
        return classRows(loadRange(schoolId, from, to, classId));
    }

    @Override
    public List<TeacherReportRow> teacherReport(Long schoolId, LocalDate from, LocalDate to) {
        requireSchool(schoolId);
        requireRange(from, to);
        List<ClassRange> ranges = loadRange(schoolId, from, to, null);
        if (ranges.isEmpty()) {
            return List.of();
        }
        Map<Long, ClassReportRow> rowByClass = new HashMap<>();
        classRows(ranges).forEach(r -> rowByClass.put(r.classId(), r));

        // معلمِ هر کلاس: teacherId خودِ کلاس یا معلمِ یک خانه‌ی برنامه (همان قاعده‌ی requireMayAccessClass)؛ خانه‌ها
        // در سالِ خودِ کلاس (یا سالِ جاری برای کلاسِ بی‌سال) و با یک query برای هر سال
        Optional<String> currentYear = currentYearCode(schoolId);
        Map<String, List<Long>> classIdsByYear = new HashMap<>();
        for (ClassRange range : ranges) {
            String year = range.cls().academicYear() != null ? range.cls().academicYear() : currentYear.orElse(null);
            if (year != null) {
                classIdsByYear.computeIfAbsent(year, y -> new ArrayList<>()).add(range.cls().id().value());
            }
        }
        Map<Long, Set<Long>> teachersByClass = new HashMap<>();
        for (ClassRange range : ranges) {
            if (range.cls().teacherId() != null) {
                teachersByClass.computeIfAbsent(range.cls().id().value(), k -> new LinkedHashSet<>())
                        .add(range.cls().teacherId());
            }
        }
        classIdsByYear.forEach((year, ids) -> timetableFacade.listEntriesForClasses(schoolId, year, ids).stream()
                .filter(e -> e.teacherUserId() != null)
                .forEach(e -> teachersByClass.computeIfAbsent(e.classId(), k -> new LinkedHashSet<>())
                        .add(e.teacherUserId())));

        Map<Long, List<ClassReportRow>> classesByTeacher = new LinkedHashMap<>();
        teachersByClass.forEach((cid, teachers) -> {
            ClassReportRow row = rowByClass.get(cid);
            if (row != null) {
                teachers.forEach(t -> classesByTeacher.computeIfAbsent(t, k -> new ArrayList<>()).add(row));
            }
        });

        Map<Long, String> names = namesByUser(schoolId);
        Comparator<ClassReportRow> byName = Comparator
                .comparing(ClassReportRow::className, Comparator.nullsLast(Comparator.<String>naturalOrder()))
                .thenComparing(ClassReportRow::classId);
        List<TeacherReportRow> result = new ArrayList<>();
        classesByTeacher.forEach((teacherId, rows) -> {
            List<ClassReportRow> sorted = rows.stream().sorted(byName).toList();
            int days = sorted.stream().mapToInt(ClassReportRow::daysTaken).sum();
            int absent = sorted.stream().mapToInt(ClassReportRow::absentDays).sum();
            int late = sorted.stream().mapToInt(ClassReportRow::lateDays).sum();
            int present = sorted.stream().mapToInt(ClassReportRow::presentDays).sum();
            result.add(new TeacherReportRow(teacherId, names.get(teacherId), sorted.size(), days, absent, late,
                    present, AttendanceMath.rangePercent(present + absent, absent), sorted));
        });
        result.sort(Comparator
                .comparing(TeacherReportRow::teacherName, Comparator.nullsLast(Comparator.<String>naturalOrder()))
                .thenComparing(TeacherReportRow::teacherUserId));
        return result;
    }

    @Override
    public StudentSheet studentSheet(Long schoolId, Long studentId, LocalDate from, LocalDate to) {
        requireSchool(schoolId);
        requireRange(from, to);
        StudentInfo student = academicFacade.findStudentInfo(studentId)
                .filter(s -> schoolId.equals(s.schoolId()))
                .orElseThrow(() -> new AttendanceException(new AttendanceError.StudentNotFound(studentId)));
        Map<Long, String> names = namesByUser(schoolId);
        List<ClassRange> ranges = loadRange(schoolId, from, to, null);
        List<ReportRow> rows = studentRows(schoolId, ranges, names, null, studentId);
        List<SheetDay> days = new ArrayList<>();
        for (ClassRange range : ranges) {
            for (MarkEntity mark : range.marks()) {
                if (mark.getStudentId().equals(studentId)) {
                    days.add(new SheetDay(mark.getDay(), range.cls().id().value(), range.cls().name(),
                            mark.getStatus(), mark.getStatus() == AttendanceStatus.ABSENT && mark.isExcused(),
                            mark.getNote()));
                }
            }
        }
        days.sort(Comparator.comparing(SheetDay::day)
                .thenComparing(SheetDay::className, Comparator.nullsLast(Comparator.<String>naturalOrder()))
                .thenComparing(SheetDay::classId));
        int absent = rows.stream().mapToInt(ReportRow::absentDays).sum();
        int present = rows.stream().mapToInt(ReportRow::presentDays).sum();
        return new StudentSheet(studentId, names.get(student.userId()), from, to,
                AttendanceMath.rangePercent(present + absent, absent), rows, days);
    }

    private static void requireRange(LocalDate from, LocalDate to) {
        String rangeProblem = AttendanceRules.rangeProblem(from, to);
        if (rangeProblem != null) {
            throw new AttendanceException(new AttendanceError.InvalidRange(rangeProblem));
        }
    }

    /** داده‌ی یک کلاس در بازه: rollها، مُهرها و مبنای روزِ هر دانش‌آموز (بر پایه‌ی فهرستِ ذخیره‌شده‌ی هر roll). */
    private record ClassRange(ClassInfo cls, int daysTaken, List<MarkEntity> marks, Map<Long, Integer> baseDays,
                              List<StudentInfo> liveRoster) {
    }

    /** یک بار rollها، مُهرها و فهرست‌های ذخیره‌شده‌ی بازه را می‌خواند؛ فقط کلاس‌های دارای roll. */
    private List<ClassRange> loadRange(Long schoolId, LocalDate from, LocalDate to, Long classId) {
        List<RollEntity> rolls = rollRepository.findBySchoolIdAndDayBetween(schoolId, from, to).stream()
                .filter(r -> classId == null || classId.equals(r.getClassId()))
                .toList();
        if (rolls.isEmpty()) {
            return List.of();
        }
        Map<Long, List<RollEntity>> rollsByClass = rolls.stream()
                .collect(Collectors.groupingBy(RollEntity::getClassId));
        Map<Long, List<MarkEntity>> marksByClass = markRepository.findBySchoolIdAndDayBetween(schoolId, from, to)
                .stream()
                .filter(m -> rollsByClass.containsKey(m.getClassId()))
                .collect(Collectors.groupingBy(MarkEntity::getClassId));
        // rollِ قدیمیِ بدونِ فهرست با فهرستِ زنده‌ی کلاس حساب می‌شود.
        Map<Long, Map<LocalDate, Set<Long>>> snapshots = rollStudentRepository
                .findBySchoolIdAndDayBetween(schoolId, from, to).stream()
                .collect(Collectors.groupingBy(RollStudentEntity::getClassId,
                        Collectors.groupingBy(RollStudentEntity::getDay,
                                Collectors.mapping(RollStudentEntity::getStudentId, Collectors.toSet()))));
        Map<Long, ClassInfo> classes = new LinkedHashMap<>();
        for (Long id : rollsByClass.keySet()) {
            academicFacade.findClass(schoolId, id).ifPresent(c -> classes.put(id, c));
        }
        Map<Long, List<StudentInfo>> rosters = academicFacade.listStudentsByClass(schoolId, classes.keySet());

        List<ClassRange> result = new ArrayList<>();
        for (ClassInfo cls : classes.values()) {
            Long id = cls.id().value();
            List<MarkEntity> classMarks = marksByClass.getOrDefault(id, List.of());
            List<StudentInfo> liveRoster = rosters.getOrDefault(id, List.of());
            Set<Long> liveIds = liveRoster.stream().map(s -> s.id().value()).collect(Collectors.toSet());
            Map<LocalDate, Set<Long>> snapshotByDay = snapshots.getOrDefault(id, Map.of());
            Map<LocalDate, Set<Long>> markedByDay = classMarks.stream()
                    .collect(Collectors.groupingBy(MarkEntity::getDay,
                            Collectors.mapping(MarkEntity::getStudentId, Collectors.toSet())));
            List<Set<Long>> rollRosters = new ArrayList<>();
            for (RollEntity roll : rollsByClass.get(id)) {
                Set<Long> snapshot = snapshotByDay.getOrDefault(roll.getDay(), Set.of());
                Set<Long> members = new HashSet<>(roll.hasRosterSnapshot(snapshot) ? snapshot : liveIds);
                members.addAll(markedByDay.getOrDefault(roll.getDay(), Set.of()));
                rollRosters.add(members);
            }
            result.add(new ClassRange(cls, rollsByClass.get(id).size(), classMarks,
                    AttendanceMath.baseDaysByStudent(rollRosters), liveRoster));
        }
        return result;
    }

    /** ردیف‌های (دانش‌آموز، کلاس)؛ {@code onlyStudentId} تهی = همه. */
    private List<ReportRow> studentRows(Long schoolId, List<ClassRange> ranges, Map<Long, String> names,
                                        String nameFilter, Long onlyStudentId) {
        List<ReportRow> rows = new ArrayList<>();
        for (ClassRange range : ranges) {
            Long id = range.cls().id().value();
            Map<Long, Integer> baseDays = range.baseDays();
            Set<Long> wanted = onlyStudentId == null ? baseDays.keySet()
                    : baseDays.containsKey(onlyStudentId) ? Set.of(onlyStudentId) : Set.of();
            if (wanted.isEmpty()) {
                continue;
            }
            for (StudentInfo student : membersOf(schoolId, range.liveRoster(), true, wanted, List.of())) {
                String name = names.get(student.userId());
                if (!AttendanceMath.nameMatches(name, nameFilter)) {
                    continue;
                }
                int absent = 0;
                int late = 0;
                for (MarkEntity mark : range.marks()) {
                    if (mark.getStudentId().equals(student.id().value())) {
                        if (mark.getStatus() == AttendanceStatus.ABSENT) {
                            absent++;
                        } else {
                            late++;
                        }
                    }
                }
                rows.add(AttendanceMath.reportRow(student.id().value(), name, id, range.cls().name(),
                        baseDays.get(student.id().value()), absent, late));
            }
        }
        rows.sort(Comparator.comparing(ReportRow::className, Comparator.nullsLast(Comparator.<String>naturalOrder()))
                .thenComparing(ReportRow::studentName, Comparator.nullsLast(Comparator.<String>naturalOrder())));
        return rows;
    }

    private static List<ClassReportRow> classRows(List<ClassRange> ranges) {
        List<ClassReportRow> rows = new ArrayList<>();
        for (ClassRange range : ranges) {
            int base = range.baseDays().values().stream().mapToInt(Integer::intValue).sum();
            int absent = 0;
            int late = 0;
            for (MarkEntity mark : range.marks()) {
                if (mark.getStatus() == AttendanceStatus.ABSENT) {
                    absent++;
                } else {
                    late++;
                }
            }
            int present = Math.max(0, base - absent);
            rows.add(new ClassReportRow(range.cls().id().value(), range.cls().name(), range.daysTaken(), absent,
                    late, present, AttendanceMath.rangePercent(present + absent, absent)));
        }
        rows.sort(Comparator.comparing(ClassReportRow::className, Comparator.nullsLast(Comparator.<String>naturalOrder()))
                .thenComparing(ClassReportRow::classId));
        return rows;
    }

    // ---- کلاس‌های قابل ثبت و مجوزِ «کلاسِ خود» / «روزِ گذشته» ----

    @Override
    public List<RecordableClass> listRecordableClasses(Long schoolId, Long actorUserId, boolean recordAny,
                                                       LocalDate day) {
        SchoolInfo school = requireSchool(schoolId);
        LocalDate on = day == null ? today(school) : day;
        Optional<String> currentYear = currentYearCode(schoolId);
        List<ClassInfo> classes = recordAny
                ? currentYearClasses(schoolId, currentYear)
                : timetableFacade.listClassesTaughtBy(schoolId, actorUserId).stream()
                        .filter(c -> c.academicYear() == null || currentYear.isEmpty()
                                || currentYear.get().equals(c.academicYear()))
                        .toList();
        Set<Long> taken = rollRepository.findBySchoolIdAndDay(schoolId, on).stream()
                .map(RollEntity::getClassId)
                .collect(Collectors.toSet());
        return classes.stream()
                .map(c -> new RecordableClass(c.id().value(), c.name(), c.section(), c.gradeLevel(),
                        taken.contains(c.id().value())))
                .sorted(Comparator.comparing(RecordableClass::name, Comparator.nullsLast(Comparator.<String>naturalOrder())))
                .toList();
    }

    @Override
    public void requireMayAccessClass(Long schoolId, Long classId, Long actorUserId, boolean recordAny) {
        requireClass(schoolId, classId);
        if (recordAny) {
            return;
        }
        boolean mine = timetableFacade.listClassesTaughtBy(schoolId, actorUserId).stream()
                .anyMatch(c -> classId.equals(c.id().value()));
        if (!mine) {
            throw new AttendanceException(new AttendanceError.NotYourClass(classId));
        }
    }

    @Override
    public void requireMayEditDay(Long schoolId, LocalDate day, boolean editPast) {
        if (editPast || day == null) {
            return;
        }
        if (day.isBefore(today(requireSchool(schoolId)))) {
            throw new AttendanceException(new AttendanceError.PastEditNotAllowed(day));
        }
    }

    // ---- عذر ----

    @Override
    @Transactional
    public ExcuseRow submitExcuse(Long schoolId, Long studentId, LocalDate day, Long submitterUserId, String note) {
        requireSchool(schoolId);
        if (studentId == null) {
            throw new AttendanceException(new AttendanceError.InvalidExcuse("شناسهٔ دانش‌آموز را ارسال کنید."));
        }
        // ولیِ فعالِ همین دانش‌آموز: هم نقشِ فعالِ PARENT و هم لینکِ واقعی
        boolean parent = iamFacade.findActiveRoleCodes(new IamFacade.UserId(submitterUserId), schoolId)
                .contains("PARENT")
                && academicFacade.listWards(submitterUserId, schoolId).stream()
                .anyMatch(w -> studentId.equals(w.id().value()));
        if (!parent) {
            throw new AttendanceException(new AttendanceError.NotYourChild(studentId));
        }
        requireDay(day);
        String noteProblem = AttendanceRules.excuseNoteProblem(note);
        if (noteProblem != null) {
            throw new AttendanceException(new AttendanceError.InvalidExcuse(noteProblem));
        }
        MarkEntity absence = markRepository.findByStudentIdAndDay(studentId, day).stream()
                .filter(m -> schoolId.equals(m.getSchoolId()) && m.getStatus() == AttendanceStatus.ABSENT)
                .findFirst()
                .orElseThrow(() -> new AttendanceException(new AttendanceError.NoAbsenceToExcuse(studentId, day)));

        Instant now = Instant.now();
        String clean = note.strip();
        ExcuseEntity excuse = excuseRepository.findByStudentIdAndDay(studentId, day).orElse(null);
        if (excuse == null) {
            excuse = new ExcuseEntity(schoolId, absence.getClassId(), day, studentId, clean, submitterUserId, now);
        } else if (excuse.getStatus() != ExcuseStatus.PENDING) {
            throw new AttendanceException(new AttendanceError.ExcuseAlreadyDecided(excuse.getId()));
        } else {
            excuse.setNote(clean);
            excuse.setSubmittedByUserId(submitterUserId);
            excuse.setSubmittedAt(now);
        }
        return excuseRows(schoolId, List.of(excuseRepository.save(excuse))).get(0);
    }

    @Override
    public List<MyStudentAttendance> listMyAttendance(Long schoolId, Long userId, LocalDate from, LocalDate to) {
        requireSchool(schoolId);
        String rangeProblem = AttendanceRules.rangeProblem(from, to);
        if (rangeProblem != null) {
            throw new AttendanceException(new AttendanceError.InvalidRange(rangeProblem));
        }
        // هر منبع به نقشِ فعالِ خودش بسته است (عضوِ سابق یا نقشِ دیگر چیزی نمی‌گیرد)
        Set<String> roles = iamFacade.findActiveRoleCodes(new IamFacade.UserId(userId), schoolId);
        Map<Long, Boolean> ownByStudent = new LinkedHashMap<>();
        Map<Long, Long> userByStudent = new HashMap<>();
        if (roles.contains("STUDENT")) {
            academicFacade.findMyEnrollment(userId, schoolId).ifPresent(e -> {
                ownByStudent.put(e.studentId().value(), true);
                userByStudent.put(e.studentId().value(), userId);
            });
        }
        if (roles.contains("PARENT")) {
            for (StudentInfo ward : academicFacade.listWards(userId, schoolId)) {
                if (ownByStudent.putIfAbsent(ward.id().value(), false) == null) {
                    userByStudent.put(ward.id().value(), ward.userId());
                }
            }
        }
        if (ownByStudent.isEmpty()) {
            return List.of();
        }

        Set<Long> ids = ownByStudent.keySet();
        Map<Long, List<MarkEntity>> marksByStudent = markRepository.findByStudentIdInAndDayBetween(ids, from, to)
                .stream()
                .filter(m -> schoolId.equals(m.getSchoolId()))
                .collect(Collectors.groupingBy(MarkEntity::getStudentId));
        Map<String, ExcuseEntity> excuseByStudentDay = new HashMap<>();
        for (ExcuseEntity e : excuseRepository.findByStudentIdInAndDayBetween(ids, from, to)) {
            if (schoolId.equals(e.getSchoolId())) {
                excuseByStudentDay.put(e.getStudentId() + "|" + e.getDay(), e);
            }
        }
        Map<Long, String> names = namesByUser(schoolId);

        List<MyStudentAttendance> result = new ArrayList<>();
        for (Map.Entry<Long, Boolean> entry : ownByStudent.entrySet()) {
            Long studentId = entry.getKey();
            List<MyDayAttendance> days = marksByStudent.getOrDefault(studentId, List.of()).stream()
                    .sorted(Comparator.comparing(MarkEntity::getDay))
                    .map(m -> {
                        // عذر فقط برای غیبتِ فعلی معنا دارد؛ عذرِ باقی‌مانده‌ی روزی که دیگر غایب نیست نادیده است
                        ExcuseEntity e = m.getStatus() == AttendanceStatus.ABSENT
                                ? excuseByStudentDay.get(studentId + "|" + m.getDay()) : null;
                        return new MyDayAttendance(m.getDay(), m.getStatus(), m.isExcused(),
                                e == null ? null : new MyExcuse(e.getId(), e.getStatus(), e.getNote()));
                    })
                    .toList();
            result.add(new MyStudentAttendance(studentId, names.get(userByStudent.get(studentId)), entry.getValue(),
                    days));
        }
        result.sort(Comparator.comparing(MyStudentAttendance::own).reversed()
                .thenComparing(MyStudentAttendance::studentName, Comparator.nullsLast(Comparator.<String>naturalOrder())));
        return result;
    }

    @Override
    public List<ExcuseRow> listExcuses(Long schoolId, ExcuseStatus status, LocalDate from, LocalDate to) {
        requireSchool(schoolId);
        if (from != null && to != null) {
            String rangeProblem = AttendanceRules.rangeProblem(from, to);
            if (rangeProblem != null) {
                throw new AttendanceException(new AttendanceError.InvalidRange(rangeProblem));
            }
        }
        LocalDate lo = from == null ? LocalDate.of(1900, 1, 1) : from;
        LocalDate hi = to == null ? LocalDate.of(9999, 12, 31) : to;
        List<ExcuseEntity> excuses = status == null
                ? excuseRepository.findBySchoolIdAndDayBetweenOrderByDayDescIdDesc(schoolId, lo, hi)
                : excuseRepository.findBySchoolIdAndStatusAndDayBetweenOrderByDayDescIdDesc(schoolId, status, lo, hi);
        return excuseRows(schoolId, excuses);
    }

    @Override
    @Transactional
    public ExcuseRow decideExcuse(Long schoolId, Long excuseId, ExcuseStatus decision, Long deciderUserId) {
        requireSchool(schoolId);
        if (decision != ExcuseStatus.APPROVED && decision != ExcuseStatus.REJECTED) {
            throw new AttendanceException(new AttendanceError.InvalidExcuse(
                    "نتیجهٔ بررسی دلیل غیبت باید APPROVED (تأیید) یا REJECTED (رد) باشد."));
        }
        ExcuseEntity found = excuseRepository.findByIdAndSchoolId(excuseId, schoolId)
                .orElseThrow(() -> new AttendanceException(new AttendanceError.ExcuseNotFound(excuseId)));
        // هم‌زمان با ذخیره‌ی حضور و غیابِ همان کلاس-روز پشتِ سر هم اجرا شود (همان قفلِ saveRoll)
        rollRepository.lockClassDay(LOCK_NAMESPACE, Objects.hash(found.getClassId(), found.getDay()));
        ExcuseEntity excuse = excuseRepository.findByIdAndSchoolId(excuseId, schoolId)
                .orElseThrow(() -> new AttendanceException(new AttendanceError.ExcuseNotFound(excuseId)));
        if (excuse.getStatus() != ExcuseStatus.PENDING) {
            throw new AttendanceException(new AttendanceError.ExcuseAlreadyDecided(excuseId));
        }
        excuse.setStatus(decision);
        excuse.setDecidedByUserId(deciderUserId);
        excuse.setDecidedAt(Instant.now());
        if (decision == ExcuseStatus.APPROVED) {
            // تأیید مُهرِ غیبتِ همان روز را در همین تراکنش «موجه» می‌کند؛ ردّ مُهر را دست نمی‌زند
            markRepository.findByClassIdAndDay(excuse.getClassId(), excuse.getDay()).stream()
                    .filter(m -> m.getStudentId().equals(excuse.getStudentId())
                            && m.getStatus() == AttendanceStatus.ABSENT)
                    .forEach(m -> {
                        m.setExcused(true);
                        markRepository.save(m);
                    });
        }
        return excuseRows(schoolId, List.of(excuseRepository.save(excuse))).get(0);
    }

    /** ردیف‌های عذر با نامِ دانش‌آموز و کلاس، با خواندنِ گروهیِ فهرستِ کلاس‌ها. */
    private List<ExcuseRow> excuseRows(Long schoolId, List<ExcuseEntity> excuses) {
        if (excuses.isEmpty()) {
            return List.of();
        }
        Set<Long> classIds = excuses.stream().map(ExcuseEntity::getClassId).collect(Collectors.toCollection(HashSet::new));
        Map<Long, String> classNames = new HashMap<>();
        for (Long id : classIds) {
            academicFacade.findClass(schoolId, id).ifPresent(c -> classNames.put(id, c.name()));
        }
        Map<Long, StudentInfo> students = new HashMap<>();
        academicFacade.listStudentsByClass(schoolId, classIds).values()
                .forEach(list -> list.forEach(s -> students.putIfAbsent(s.id().value(), s)));
        Map<Long, String> names = namesByUser(schoolId);
        List<ExcuseRow> rows = new ArrayList<>();
        for (ExcuseEntity e : excuses) {
            StudentInfo student = students.get(e.getStudentId());
            if (student == null) {
                // دانش‌آموزی که دیگر در فهرستِ کلاس نیست (ارتقا/ترک)
                student = academicFacade.findStudentInfo(e.getStudentId())
                        .filter(s -> schoolId.equals(s.schoolId())).orElse(null);
            }
            rows.add(new ExcuseRow(e.getId(), e.getStudentId(), student == null ? null : names.get(student.userId()),
                    e.getClassId(), classNames.get(e.getClassId()), e.getDay(), e.getNote(), e.getStatus(),
                    e.getSubmittedAt(), e.getDecidedAt()));
        }
        return rows;
    }

    // ---- کمکی‌ها ----

    /** یک کلاسِ روز: خودِ کلاس، گرفته‌شدن، اعضا (فهرست به‌علاوه‌ی مُهرداران) و مُهرهایش. */
    private record DayClass(ClassInfo cls, boolean taken, List<StudentInfo> students, List<MarkEntity> marks) {
    }

    /**
     * کلاس‌های سالِ جاریِ مدرسه (به‌علاوه‌ی کلاسِ هر سالی که همان روز حضور و غیابش گرفته شده) با اعضا و مُهرهای
     * همان روز؛ با یک خواندنِ گروهیِ اعضا.
     */
    private List<DayClass> loadDay(Long schoolId, LocalDate day) {
        Map<Long, RollEntity> rollsByClass = rollRepository.findBySchoolIdAndDay(schoolId, day).stream()
                .collect(Collectors.toMap(RollEntity::getClassId, Function.identity()));
        Map<Long, ClassInfo> classes = new LinkedHashMap<>();
        currentYearClasses(schoolId, currentYearCode(schoolId)).forEach(c -> classes.put(c.id().value(), c));
        for (Long id : rollsByClass.keySet()) {
            if (!classes.containsKey(id)) {
                academicFacade.findClass(schoolId, id).ifPresent(c -> classes.put(id, c));
            }
        }
        Map<Long, List<MarkEntity>> marksByClass = markRepository.findBySchoolIdAndDay(schoolId, day).stream()
                .collect(Collectors.groupingBy(MarkEntity::getClassId));
        Map<Long, Set<Long>> snapshots = rollStudentRepository.findBySchoolIdAndDay(schoolId, day).stream()
                .collect(Collectors.groupingBy(RollStudentEntity::getClassId,
                        Collectors.mapping(RollStudentEntity::getStudentId, Collectors.toSet())));
        Map<Long, List<StudentInfo>> rosters = academicFacade.listStudentsByClass(schoolId, classes.keySet());
        List<DayClass> result = new ArrayList<>();
        for (ClassInfo cls : classes.values()) {
            Long id = cls.id().value();
            List<MarkEntity> marks = marksByClass.getOrDefault(id, List.of());
            RollEntity roll = rollsByClass.get(id);
            Set<Long> snapshot = snapshots.getOrDefault(id, Set.of());
            boolean taken = roll != null;
            result.add(new DayClass(cls, taken,
                    membersOf(schoolId, rosters.getOrDefault(id, List.of()),
                            taken && roll.hasRosterSnapshot(snapshot), snapshot, marks),
                    marks));
        }
        return result;
    }

    /**
     * اعضای یک (کلاس، روز): اگر rollِ آن روز فهرستِ ذخیره‌شده (snapshot) دارد همان (به‌علاوه‌ی مُهرداران)، وگرنه
     * (روزِ ثبت‌نشده یا rollِ قدیمیِ بدونِ فهرست) فهرستِ زنده‌ی کلاس به‌علاوه‌ی مُهرداران. نامِ دانش‌آموزی که دیگر در
     * کلاس نیست از {@code findStudentInfo} می‌آید.
     */
    private List<StudentInfo> membersOf(Long schoolId, List<StudentInfo> liveRoster, boolean captured, Set<Long> snapshot,
                                        List<MarkEntity> marks) {
        if (!captured) {
            return withMarkedStudents(schoolId, liveRoster, marks);
        }
        Map<Long, StudentInfo> live = new HashMap<>();
        liveRoster.forEach(s -> live.put(s.id().value(), s));
        Set<Long> ids = new LinkedHashSet<>(snapshot);
        marks.forEach(m -> ids.add(m.getStudentId()));
        List<StudentInfo> members = new ArrayList<>();
        for (Long studentId : ids) {
            StudentInfo student = live.get(studentId);
            if (student == null) {
                student = academicFacade.findStudentInfo(studentId)
                        .filter(s -> schoolId.equals(s.schoolId())).orElse(null);
            }
            if (student != null) {
                members.add(student);
            }
        }
        return members;
    }

    /** فهرستِ کلاس به‌علاوه‌ی دانش‌آموزی که مُهر دارد ولی دیگر در فهرست نیست (تاریخچه می‌ماند). */
    private List<StudentInfo> withMarkedStudents(Long schoolId, List<StudentInfo> roster, List<MarkEntity> marks) {
        Map<Long, StudentInfo> byId = new LinkedHashMap<>();
        roster.forEach(s -> byId.put(s.id().value(), s));
        for (MarkEntity mark : marks) {
            if (!byId.containsKey(mark.getStudentId())) {
                academicFacade.findStudentInfo(mark.getStudentId())
                        .filter(s -> schoolId.equals(s.schoolId()))
                        .ifPresent(s -> byId.put(s.id().value(), s));
            }
        }
        return new ArrayList<>(byId.values());
    }

    private Optional<String> currentYearCode(Long schoolId) {
        return schoolFacade.findCurrentAcademicYear(new SchoolId(schoolId)).map(SchoolFacade.AcademicYearInfo::code);
    }

    /** مدرسه‌ی بدون سالِ جاری همه‌ی کلاس‌هایش را می‌دهد (هیچ سالی حدس زده نمی‌شود). */
    private List<ClassInfo> currentYearClasses(Long schoolId, Optional<String> currentYear) {
        return currentYear.isPresent()
                ? academicFacade.listClasses(schoolId, currentYear.get())
                : academicFacade.listClasses(schoolId);
    }

    /** نامِ کاربران با یک query؛ {@code userId ← fullName}. */
    private Map<Long, String> namesByUser(Long schoolId) {
        Map<Long, String> names = new HashMap<>();
        iamFacade.findMembershipsBySchool(schoolId)
                .forEach(m -> names.putIfAbsent(m.userId().value(), m.fullName()));
        return names;
    }

    private SchoolInfo requireSchool(Long schoolId) {
        return schoolFacade.findSchool(new SchoolId(schoolId))
                .orElseThrow(() -> new AttendanceException(new AttendanceError.SchoolNotFound(schoolId)));
    }

    private ClassInfo requireClass(Long schoolId, Long classId) {
        return academicFacade.findClass(schoolId, classId)
                .orElseThrow(() -> new AttendanceException(new AttendanceError.ClassNotFound(classId)));
    }

    /** کلاس باید از سالِ جاری یا «بدون سال» باشد (قاعده ۲)؛ مدرسه‌ی بدون سالِ جاری محدودیتی ندارد. */
    private void requireCurrentYear(Long schoolId, ClassInfo cls) {
        if (cls.academicYear() == null) {
            return;
        }
        currentYearCode(schoolId).ifPresent(current -> {
            if (!current.equals(cls.academicYear())) {
                throw new AttendanceException(new AttendanceError.ClassNotInCurrentYear(
                        cls.id().value(), cls.academicYear(), current));
            }
        });
    }

    private static void requireDay(LocalDate day) {
        if (day == null) {
            throw new AttendanceException(new AttendanceError.InvalidAttendanceDay(null, "تاریخ را مشخص کنید."));
        }
    }

    private boolean isSchoolDay(SchoolInfo school, LocalDate day) {
        return AttendanceRules.isSchoolDay(school.weekStart(), day, schoolFacade.isClosedDay(school.id(), day));
    }

    /** «امروز» به وقتِ منطقه‌ی زمانیِ خودِ مدرسه؛ منطقه‌ی نامعتبر به منطقه‌ی سرور برمی‌گردد. */
    private static LocalDate today(SchoolInfo school) {
        return LocalDate.now(zoneOf(school));
    }

    private static ZoneId zoneOf(SchoolInfo school) {
        try {
            return ZoneId.of(school.timezone());
        } catch (DateTimeException | NullPointerException e) {
            return ZoneId.systemDefault();
        }
    }
}
