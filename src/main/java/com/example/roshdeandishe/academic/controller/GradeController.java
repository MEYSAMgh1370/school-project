package com.example.roshdeandishe.academic.controller;

import com.example.roshdeandishe.academic.AcademicFacade;
import com.example.roshdeandishe.academic.AcademicFacade.GradeId;
import com.example.roshdeandishe.academic.AcademicFacade.GradeInfo;
import com.example.roshdeandishe.academic.GradingTerm;
import com.example.roshdeandishe.academic.dto.response.CourseResponse;
import com.example.roshdeandishe.academic.dto.response.GradeResponse;
import com.example.roshdeandishe.academic.dto.request.RecordGradeRequest;
import com.example.roshdeandishe.iam.shared.RequiresModule;
import com.example.roshdeandishe.iam.shared.RequiresPermission;
import com.example.roshdeandishe.platform.TenantContext;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * دفترچه‌نمره‌ی ادمین/معلم: ثبت و مشاهده‌ی نمرات یک کلاس. طبق تصمیم صریح
 * (CLAUDE.md §11 Q8، حل‌شده)، هر دو عملیات این کنترلر عمداً با GRADES_EDIT
 * گیت می‌شوند - نه GRADES_VIEW که STUDENT/PARENT هم دارند (برای «نمره‌های
 * خودم»، رجوع کنید به MyGradesController). اگر مشاهده‌ی این endpoint هم با
 * GRADES_VIEW مجاز بود، یک دانش‌آموز می‌توانست با فراخوانی مستقیمِ همین
 * مسیر، نمره‌ی کل هم‌کلاسی‌هایش را ببیند - همان کلاس باگی که CLASS_VIEW
 * برای ClassController حل کرد، ولی اینجا راه‌حل معکوس است: باریک‌تر کردنِ
 * Permission، نه بازتر کردنِ آن.
 * <p>
 * {@code @RequiresModule("ACADEMIC")} در سطح کلاس - همان لایه‌ی اول کنترل
 * دسترسی دولایه، رجوع کنید به ClassController/StudentController.
 */
@RestController
@RequestMapping("/api/admin/schools/{schoolId}/grades")
@RequiresModule("ACADEMIC")
public class GradeController {

    private final AcademicFacade academicFacade;
    private final AcademicYearVisibility yearVisibility;

    public GradeController(AcademicFacade academicFacade, AcademicYearVisibility yearVisibility) {
        this.academicFacade = academicFacade;
        this.yearVisibility = yearVisibility;
    }

    @PostMapping
    @RequiresPermission("GRADES_EDIT")
    public GradeResponse recordGrade(@PathVariable Long schoolId, @RequestBody RecordGradeRequest request) {
        TenantContext.requireMatches(schoolId);
        // معلم فقط در سالِ جاری می‌نویسد؛ مدیر در هر سال (academic-year.md فاز ۱)
        yearVisibility.requireVisible(schoolId, request.academicYear());

        GradeId gradeId = academicFacade.recordGrade(
                schoolId, request.studentId(), request.classId(), request.academicYear(), request.term(),
                request.descriptiveLevel(), request.numericScore(), request.comment(), request.courseId());
        return toResponse(academicFacade.getGrade(gradeId.value()));
    }

    @GetMapping("/averages")
    @RequiresPermission("GRADES_EDIT")
    public List<AcademicFacade.GradeAverage> averages(@PathVariable Long schoolId, @RequestParam String academicYear) {
        TenantContext.requireMatches(schoolId);
        yearVisibility.requireVisible(schoolId, academicYear);
        return academicFacade.gradeAverages(schoolId, academicYear);
    }

    @GetMapping
    @RequiresPermission("GRADES_EDIT")
    public List<GradeResponse> listGrades(
            @PathVariable Long schoolId,
            @RequestParam Long classId,
            @RequestParam String academicYear,
            @RequestParam GradingTerm term,
            @RequestParam(required = false) Long courseId
    ) {
        TenantContext.requireMatches(schoolId);
        yearVisibility.requireVisible(schoolId, academicYear);

        // courseId خالی = فقط «نمرهٔ کل» (همان رفتار پیش از نمره‌ی هر درس)
        return academicFacade.listGradesForClass(schoolId, classId, academicYear, term, courseId).stream()
                .map(GradeController::toResponse)
                .toList();
    }

    /**
     * درس‌های سراسریِ هم‌پایه‌ی یک کلاس برای انتخابگر درس در دفتر نمرات. فهرست
     * فقط‌خواندنی است؛ مثل بقیه‌ی این کنترلر با GRADES_EDIT گیت می‌شود.
     */
    @GetMapping("/courses")
    @RequiresPermission("GRADES_EDIT")
    public List<CourseResponse> listCourses(@PathVariable Long schoolId, @RequestParam Long classId,
                                            @RequestParam(required = false) String academicYear) {
        TenantContext.requireMatches(schoolId);
        if (academicYear != null) {
            yearVisibility.requireVisible(schoolId, academicYear);
        }

        // سالِ اختیاری: فقط درس‌هایی که برای آن سال ارائه می‌شوند (بازه‌ی اعتبارِ درس)
        return academicFacade.listCoursesForClass(schoolId, classId, academicYear).stream()
                .map(course -> new CourseResponse(course.id().value(), course.gradeLevel(), course.name()))
                .toList();
    }

    private static GradeResponse toResponse(GradeInfo info) {
        return new GradeResponse(
                info.id().value(), info.studentId().value(), info.classId().value(), info.academicYear(),
                info.term(), info.scheme(), info.descriptiveLevel(), info.numericScore(), info.comment(),
                info.recordedByUserId(), info.recordedAt(), info.courseId(), info.courseName()
        );
    }
}
