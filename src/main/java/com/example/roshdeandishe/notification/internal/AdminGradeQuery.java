package com.example.roshdeandishe.notification.internal;

import com.example.roshdeandishe.academic.AcademicFacade;
import com.example.roshdeandishe.academic.AcademicFacade.ClassInfo;
import com.example.roshdeandishe.academic.AcademicFacade.GradeInfo;
import com.example.roshdeandishe.academic.AcademicFacade.StudentInfo;
import com.example.roshdeandishe.academic.GradingScheme;
import com.example.roshdeandishe.academic.StudentStatus;
import com.example.roshdeandishe.iam.AccessContext.SchoolContext;
import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.IamFacade.MembershipInfo;
import com.example.roshdeandishe.iam.IamFacade.ModuleCode;
import com.example.roshdeandishe.iam.IamFacade.PermissionCode;
import com.example.roshdeandishe.notification.internal.BaleClient.InlineButton;
import com.example.roshdeandishe.notification.internal.BotRouter.Reply;
import com.example.roshdeandishe.notification.internal.CallbackCodec.AdminGradeSelection;
import com.example.roshdeandishe.school.SchoolFacade;
import com.example.roshdeandishe.school.SchoolFacade.SchoolId;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
class AdminGradeQuery {

    private static final List<Integer> THRESHOLDS = List.of(10, 12, 15, 17, 18);
    private static final int DETAILS_PAGE_SIZE = 8;
    private static final Comparator<GradeInfo> GRADE_ORDER = Comparator.comparing(GradeInfo::term)
            .thenComparing(GradeInfo::recordedAt).thenComparing(g -> g.id().value());
    private static final Comparator<GradeInfo> DETAIL_ORDER = Comparator.comparing(GradeInfo::numericScore)
            .reversed().thenComparing(g -> g.studentId().value());

    private record Detail(ClassInfo classroom, long userId, BigDecimal score) {
    }

    private final AcademicFacade academic;
    private final IamFacade iam;
    private final SchoolFacade schools;

    AdminGradeQuery(AcademicFacade academic, IamFacade iam, SchoolFacade schools) {
        this.academic = academic;
        this.iam = iam;
        this.schools = schools;
    }

    Reply answer(BotContext ctx, BotTarget.School school, AdminGradeSelection selection) {
        long schoolId = school.schoolId();
        SchoolContext access = new SchoolContext(schoolId);
        if (!iam.checkAccess(ctx.userId(), new ModuleCode("ACADEMIC"), access).isGranted()
                || !iam.checkPermission(ctx.userId(), new PermissionCode("GRADES_EDIT"), access).isGranted()) {
            return Reply.plain(BotTexts.NOT_AVAILABLE);
        }

        String header = BotTexts.schoolHeader(school.schoolName());
        var currentYear = schools.findCurrentAcademicYear(new SchoolId(schoolId));
        if (currentYear.isEmpty()) {
            return Reply.plain(header + "\n" + BotTexts.ADMIN_NO_YEAR);
        }
        String year = currentYear.get().code();
        List<ClassInfo> classes = academic.listClasses(schoolId, year);
        if (classes.isEmpty()) {
            return Reply.plain(header + "\n" + BotTexts.ADMIN_NO_CLASSES);
        }
        if (selection == null) {
            return chooseGrade(schoolId, classes, BotTexts.CHOOSE_GRADE);
        }

        List<ClassInfo> selected = classes.stream().filter(c -> c.gradeLevel() == selection.gradeLevel()).toList();
        if (selected.isEmpty()) {
            return chooseGrade(schoolId, classes, BotTexts.ADMIN_GRADE_NOT_IN_SCHOOL);
        }
        List<ClassInfo> numeric = selected.stream().filter(c -> c.gradingScheme() == GradingScheme.NUMERIC)
                .sorted(Comparator.comparing(c -> c.id().value()))
                .toList();
        if (numeric.isEmpty()) {
            return Reply.plain(header + "\n" + BotTexts.ADMIN_DESCRIPTIVE);
        }
        if (selection.threshold() == null) {
            List<List<InlineButton>> choices = THRESHOLDS.stream().map(BigDecimal::valueOf)
                    .map(threshold -> List.of(new InlineButton(BotTexts.thresholdChoice(threshold),
                            CallbackCodec.encodeAdminGrade(schoolId, selection.gradeLevel(), threshold))))
                    .toList();
            return new Reply(BotTexts.CHOOSE_THRESHOLD, choices);
        }

        return summarize(schoolId, year, header, selection, numeric);
    }

    private static Reply chooseGrade(long schoolId, List<ClassInfo> classes, String prompt) {
        List<List<InlineButton>> choices = classes.stream().map(ClassInfo::gradeLevel).distinct().sorted()
                .map(grade -> List.of(new InlineButton(BotTexts.gradeName(grade),
                        CallbackCodec.encodeAdminGrade(schoolId, grade, null))))
                .toList();
        return new Reply(prompt, choices);
    }

    private Reply summarize(long schoolId, String year, String header, AdminGradeSelection selection,
                            List<ClassInfo> classes) {
        List<Long> classIds = classes.stream().map(c -> c.id().value()).toList();
        Map<Long, List<StudentInfo>> rosters = academic.listStudentsByClass(schoolId, classIds);
        Map<Long, StudentInfo> students = new HashMap<>();
        for (Long classId : classIds) {
            for (StudentInfo student : rosters.getOrDefault(classId, List.of())) {
                if (student.status() == StudentStatus.ACTIVE && student.classId() != null
                        && classId.equals(student.classId().value())) {
                    students.put(student.id().value(), student);
                }
            }
        }

        List<GradeInfo> grades = students.isEmpty() ? List.of()
                : academic.listGradesForStudents(schoolId, List.copyOf(students.keySet()));
        Map<Long, GradeInfo> latest = grades.stream()
                .filter(g -> year.equals(g.academicYear()) && g.courseId() == null
                        && g.scheme() == GradingScheme.NUMERIC && g.numericScore() != null
                        && students.containsKey(g.studentId().value()))
                .collect(Collectors.toMap(g -> g.studentId().value(), Function.identity(), BinaryOperator.maxBy(GRADE_ORDER)));
        Map<Long, List<GradeInfo>> matches = latest.values().stream()
                .filter(g -> g.numericScore().compareTo(selection.threshold()) > 0)
                .collect(Collectors.groupingBy(g -> students.get(g.studentId().value()).classId().value()));
        long total = matches.values().stream().mapToLong(List::size).sum();

        List<String> lines = new ArrayList<>();
        lines.add(header);
        lines.add(BotTexts.adminGradeSummary(selection.gradeLevel(), selection.threshold(), year, total));
        if (total == 0) {
            lines.add(BotTexts.ADMIN_NONE_ABOVE);
            return Reply.plain(String.join("\n", lines));
        }
        if (selection.detailPage() != null) {
            return details(selection, classes, students, matches, lines);
        }
        for (ClassInfo classroom : classes) {
            List<GradeInfo> classMatches = matches.get(classroom.id().value());
            if (classMatches != null) {
                lines.add(BotTexts.adminClassCount(classroom.name(), classroom.section(), classMatches.size()));
            }
        }
        return new Reply(String.join("\n", lines),
                List.of(List.of(detailButton(BotTexts.ADMIN_SHOW_DETAILS, selection, 0))));
    }

    private Reply details(AdminGradeSelection selection, List<ClassInfo> classes, Map<Long, StudentInfo> students,
                          Map<Long, List<GradeInfo>> matches, List<String> lines) {
        List<Detail> ordered = classes.stream()
                .flatMap(classroom -> matches.getOrDefault(classroom.id().value(), List.of()).stream()
                        .sorted(DETAIL_ORDER)
                        .map(g -> new Detail(classroom, students.get(g.studentId().value()).userId(), g.numericScore())))
                .toList();
        int lastPage = (ordered.size() - 1) / DETAILS_PAGE_SIZE;
        int page = Math.min(selection.detailPage(), lastPage);
        int from = page * DETAILS_PAGE_SIZE;
        int to = from + Math.min(DETAILS_PAGE_SIZE, ordered.size() - from);
        List<Detail> visible = ordered.subList(from, to);
        Set<Long> userIds = visible.stream().map(Detail::userId).collect(Collectors.toSet());
        Map<Long, String> names = iam.findMembershipsBySchool(selection.schoolId()).stream()
                .filter(m -> m.active() && "STUDENT".equals(m.roleCode()) && userIds.contains(m.userId().value()))
                .filter(m -> m.fullName() != null && !m.fullName().isBlank())
                .collect(Collectors.toMap(m -> m.userId().value(), MembershipInfo::fullName, (first, other) -> first));

        ClassInfo previousClass = null;
        for (Detail detail : visible) {
            ClassInfo classroom = detail.classroom();
            if (!classroom.equals(previousClass)) {
                lines.add(BotTexts.adminClassCount(classroom.name(), classroom.section(),
                        matches.get(classroom.id().value()).size()));
                previousClass = classroom;
            }
            String name = names.getOrDefault(detail.userId(), BotTexts.studentFallback(detail.userId()));
            lines.add(BotTexts.adminStudentScore(name, detail.score()));
        }

        List<InlineButton> navigation = new ArrayList<>();
        if (page > 0) {
            navigation.add(detailButton(BotTexts.ADMIN_PREVIOUS_DETAILS, selection, page - 1));
        }
        if (page < lastPage) {
            navigation.add(detailButton(BotTexts.ADMIN_NEXT_DETAILS, selection, page + 1));
        }
        return new Reply(String.join("\n", lines), navigation.isEmpty() ? List.of() : List.of(navigation));
    }

    private static InlineButton detailButton(String text, AdminGradeSelection selection, int page) {
        return new InlineButton(text, CallbackCodec.encodeAdminGradeDetails(selection, page));
    }
}
