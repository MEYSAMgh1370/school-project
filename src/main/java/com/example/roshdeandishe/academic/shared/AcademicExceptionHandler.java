package com.example.roshdeandishe.academic.shared;

import com.example.roshdeandishe.platform.ProblemDetailFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * {@code @Order(0)}: باید قبل از {@code PlatformExceptionHandler}
 * ({@code @Order(Integer.MAX_VALUE)}) اجرا شود، وگرنه هر دو روی مقدار
 * پیش‌فرض {@code Ordered.LOWEST_PRECEDENCE} تساوی می‌خورند و نتیجه به
 * ترتیب نامعین ثبت beanها بستگی پیدا می‌کند.
 * <p>
 * ⚠️ نام Bean از طریق {@code @Component("...")} تنظیم شده، نه
 * {@code @RestControllerAdvice("...")}. {@code value()} در
 * {@code @ControllerAdvice} با {@code @AliasFor("basePackages")} به
 * {@code basePackages} (یک {@code String[]}) نگاشت می‌شود - پاس دادن رشته
 * به آن، Advice را به کنترلرهای زیرِ پکیجی به همان نام محدود می‌کند (که
 * وجود ندارد)، و این handler را برای همیشه غیرقابل‌اعمال بر هر کنترلر
 * واقعی می‌کند، صرف‌نظر از @Order. تأیید شده با اجرای واقعی HTTP.
 */
@RestControllerAdvice
@Component("academicGlobalExceptionHandler")
@Order(0)
public class AcademicExceptionHandler {

    @ExceptionHandler(AcademicException.class)
    public ProblemDetail handleAcademicException(AcademicException ex) {
        return switch (ex.error()) {
            case AcademicError.StudentNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "student-not-found",
                    "دانش‌آموز یافت نشد",
                    "دانش‌آموزی با شناسه " + e.studentId() + " یافت نشد."
            );
            case AcademicError.DisciplinaryRecordNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "disciplinary-record-not-found", "سابقهٔ انضباطی یافت نشد", ex.getMessage());
            case AcademicError.DisciplinaryRecordChanged e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "disciplinary-record-changed", "سابقهٔ انضباطی تغییر کرده است", ex.getMessage());
            case AcademicError.InvalidDisciplinaryRecord e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-disciplinary-record", "سابقهٔ انضباطی نامعتبر است", ex.getMessage());
            case AcademicError.HomeworkNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "homework-not-found", "تکلیف یا پاسخ یافت نشد", ex.getMessage());
            case AcademicError.InvalidHomework e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-homework", "اطلاعات تکلیف نامعتبر است", ex.getMessage());
            case AcademicError.HomeworkSubmissionChanged e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "homework-submission-changed", "پاسخ تغییر کرده است", ex.getMessage());
            case AcademicError.HomeworkClosed e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "homework-closed", "امکان ارسال پاسخ یا بازخورد وجود ندارد", ex.getMessage());
            case AcademicError.HomeworkReviewNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "homework-review-not-found", "درخواست بررسی یافت نشد", ex.getMessage());
            case AcademicError.HomeworkReviewConflict e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "homework-review-conflict", "وضعیت بررسی تکلیف تغییر کرده است", ex.getMessage());
            case AcademicError.HomeworkSelfReview e -> ProblemDetailFactory.problem(
                    HttpStatus.FORBIDDEN, "homework-self-review", "بررسی تکلیف خودتان مجاز نیست", ex.getMessage());
            case AcademicError.HomeworkAuthorIneligible e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "homework-author-ineligible", "دسترسی نویسندهٔ تکلیف تغییر کرده است", ex.getMessage());
            case AcademicError.ClassNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "class-not-found",
                    "کلاس یافت نشد",
                    "کلاسی با شناسه " + e.classId() + " یافت نشد."
            );
            case AcademicError.GuardianNotEligible e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "guardian-not-eligible",
                    "عضویت فعال با نقش والد لازم است",
                    "کاربر " + e.guardianUserId() + " در این مدرسه عضویت فعال با نقش والد ندارد."
            );
            case AcademicError.StudentNotInClass e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "student-not-in-class",
                    "دانش‌آموز عضو این کلاس نیست",
                    "دانش‌آموز " + e.studentId() + " در حال حاضر عضو کلاس " + e.classId() + " نیست."
            );
            case AcademicError.GradingSchemeMismatch e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "grading-scheme-mismatch",
                    "نمره با شیوهٔ نمره‌دهی کلاس سازگار نیست",
                    "شیوهٔ نمره‌دهی این کلاس " + e.expectedScheme() + " است. نمره را فقط با فیلد مربوط به همین شیوه ارسال کنید."
            );
            case AcademicError.InvalidGrade e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-grade",
                    "نمره نامعتبر است",
                    e.reason()
            );
            case AcademicError.GradeNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "grade-not-found",
                    "نمره یافت نشد",
                    "نمره‌ای با شناسه " + e.gradeId() + " یافت نشد."
            );
            case AcademicError.CourseNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "course-not-found",
                    "درس یافت نشد",
                    "درسی با شناسه " + e.courseId() + " یافت نشد."
            );
            case AcademicError.CourseNotForClass e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "course-not-for-class",
                    "درس برای پایهٔ این کلاس تعریف نشده است",
                    "درس " + e.courseId() + " برای پایهٔ کلاس " + e.classId() + " تعریف نشده است."
            );
            case AcademicError.AcademicYearNotAllowed e -> ProblemDetailFactory.problem(
                    HttpStatus.FORBIDDEN, "academic-year-not-allowed",
                    "دسترسی به این سال تحصیلی مجاز نیست",
                    "شما اجازهٔ مشاهدهٔ اطلاعات سال تحصیلی درخواستی («" + e.academicYear() + "») را ندارید."
            );
            case AcademicError.CourseNotValidForYear e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "course-not-valid-for-year",
                    "این درس در این سال تحصیلی ارائه نمی‌شود",
                    "درس " + e.courseId() + " برای سال «" + e.academicYear() + "» معتبر نیست."
            );
            case AcademicError.CourseNotGradable e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "course-not-gradable",
                    "این درس در کارنامه نمی‌آید",
                    "درس " + e.courseId() + " فقط در برنامهٔ کلاسی دیده می‌شود و نمی‌توان برای آن نمره ثبت کرد."
            );
            case AcademicError.InvalidAcademicYear e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-academic-year",
                    "سال تحصیلی نامعتبر است",
                    "سال تحصیلی «" + e.academicYear() + "» در فهرست سال‌ها نیست."
            );
            case AcademicError.YearNotChosen e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "year-not-chosen",
                    "سال تحصیلی جاری انتخاب نشده است",
                    "سال تحصیلی جاری را در بخش «سال تحصیلی» صفحهٔ «تنظیمات مدرسه» انتخاب کنید."
            );
            case AcademicError.InvalidRollover e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-rollover",
                    "درخواست ارتقا یا ثبت اطلاعات در سال تحصیلی نامعتبر است",
                    e.reason()
            );
            case AcademicError.ClassNotInYear e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "class-not-in-year",
                    "کلاس برای سال دیگری است",
                    "کلاس " + e.classId() + " برای سال «" + e.classYear() + "» است؛ کلاسی از سال «" + e.expectedYear() + "» انتخاب کنید."
            );
            case AcademicError.ClassGradeMismatch e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "class-grade-mismatch",
                    "پایهٔ کلاس با پایهٔ دانش‌آموز یکی نیست",
                    "کلاس " + e.classId() + " برای پایهٔ " + e.classGrade() + " است. برای این دانش‌آموز کلاسی در پایهٔ " + e.expectedGrade() + " انتخاب کنید."
            );
            case AcademicError.InvalidTrack e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-track",
                    "رشته نامعتبر است",
                    "رشتهٔ «" + e.track() + "» نامعتبر است. یکی از رشته‌های ریاضی، تجربی یا انسانی را انتخاب کنید."
            );
            case AcademicError.TrackNeedsCurrentYear e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "track-needs-current-year",
                    "مدرسه سال تحصیلی جاری ندارد",
                    "رشته در ثبت‌نام سال جاری ذخیره می‌شود. ابتدا سال تحصیلی جاری را در صفحهٔ «تنظیمات مدرسه» انتخاب کنید."
            );
            case AcademicError.StudentNotEnrolledInYear e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "student-not-enrolled-in-year",
                    "دانش‌آموز در این سال تحصیلی ثبت‌نام نشده است",
                    "دانش‌آموز " + e.studentId() + " در سال تحصیلی «" + e.academicYear()
                            + "» ثبت‌نام نشده است. ابتدا او را در همین سال ثبت‌نام کنید."
            );
            case AcademicError.NoAcademicYearForDate e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "no-academic-year-for-date",
                    "برای این تاریخ سال تحصیلی تعریف نشده است",
                    "تاریخ " + e.date() + " در محدودهٔ هیچ سال تحصیلی تعریف‌شده‌ای نیست."
            );
            case AcademicError.NoCurrentAcademicYear e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "no-current-academic-year",
                    "مدرسه سال تحصیلی جاری ندارد",
                    "سال تحصیلی را مشخص کنید یا ابتدا سال تحصیلی جاری مدرسه را تعیین کنید."
            );
            case AcademicError.PromotionRunNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "promotion-run-not-found",
                    "نوبت ارتقا یافت نشد",
                    "نوبت ارتقا با شناسهٔ " + e.runId() + " یافت نشد."
            );
            case AcademicError.PromotionRunNotUndoable e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "promotion-run-not-undoable",
                    "این نوبت ارتقا قابل لغو نیست",
                    e.reason()
            );
            case AcademicError.PeriodNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "period-not-found",
                    "زنگ یافت نشد",
                    "زنگی با شناسه " + e.periodId() + " یافت نشد."
            );
            case AcademicError.InvalidPeriod e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-period",
                    "زنگ نامعتبر است",
                    e.reason()
            );
            case AcademicError.PeriodOverlaps e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "period-overlaps",
                    "زمان زنگ با زنگ دیگری هم‌پوشانی دارد",
                    "این زنگ با زنگ " + e.otherPeriodId() + " همان مدرسه و سال هم‌پوشانی دارد."
            );
            case AcademicError.PeriodHasEntries e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "period-has-entries",
                    "زنگ در برنامه به کار رفته است",
                    "زنگ " + e.periodId() + " در برنامهٔ کلاسی استفاده شده است. پیش از حذف زنگ، خانه‌های مربوط به آن را در برنامه خالی کنید."
            );
            case AcademicError.ActivityNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "activity-not-found",
                    "فعالیت یافت نشد",
                    "فعالیتی با شناسه " + e.activityId() + " یافت نشد."
            );
            case AcademicError.ActivityNameTaken e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "activity-name-taken",
                    "نام فعالیت تکراری است",
                    "فعالیتی با نام «" + e.name() + "» قبلاً ثبت شده است."
            );
            case AcademicError.ActivityNotEditable e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "activity-not-editable",
                    "فعالیت پیش‌فرض قابل تغییر نیست",
                    "فعالیت " + e.activityId() + " فعالیت پیش‌فرض سامانه است. فقط می‌توانید فعالیت‌های مدرسهٔ خود را تغییر دهید."
            );
            case AcademicError.ActivityInUse e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "activity-in-use",
                    "فعالیت در برنامه به کار رفته است",
                    "فعالیت " + e.activityId() + " در برنامهٔ کلاسی استفاده شده است. پیش از حذف فعالیت، خانه‌های مربوط به آن را در برنامه خالی کنید."
            );
            case AcademicError.InvalidTimetableEntry e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-timetable-entry",
                    "اطلاعات خانهٔ برنامهٔ کلاسی نامعتبر است",
                    e.reason()
            );
            case AcademicError.TeacherNotEligible e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "teacher-not-eligible",
                    "کاربر در این مدرسه نقش معلم فعال ندارد",
                    "کاربر " + e.teacherUserId() + " در این مدرسه عضویت فعال با نقش معلم ندارد."
            );
            case AcademicError.TeacherDoubleBooked e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "teacher-double-booked",
                    "معلم در همین زمان کلاس دیگری دارد",
                    "این معلم در همین روز و زنگ کلاس دیگری دارد."
            );
            case AcademicError.SchoolNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "school-not-found",
                    "مدرسه یافت نشد",
                    "مدرسه‌ای با شناسه " + e.schoolId() + " یافت نشد."
            );
            case AcademicError.InvalidGradeLevel e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-grade-level",
                    "پایهٔ تحصیلی نامعتبر است",
                    "پایهٔ " + e.gradeLevel() + " خارج از محدودهٔ پایه‌های این مدرسه ("
                            + e.minGrade() + " تا " + e.maxGrade() + ") است."
            );
            case AcademicError.InvalidCourse e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-course",
                    "درس نامعتبر است",
                    e.reason()
            );
            case AcademicError.InvalidCourseGradeLevel e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-course-grade-level",
                    "پایهٔ درس نامعتبر است",
                    "پایهٔ درس باید بین ۱ تا ۱۲ باشد. پایهٔ واردشده: " + e.gradeLevel() + "."
            );
        };
    }
}
