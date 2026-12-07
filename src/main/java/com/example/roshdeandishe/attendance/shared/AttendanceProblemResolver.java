package com.example.roshdeandishe.attendance.shared;

import com.example.roshdeandishe.platform.ProblemDetailFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

/**
 * نگاشت AttendanceError به ProblemDetail، جدا از handler تا بدون MVC قابل unit-test باشد
 * (الگوی FinanceProblemResolver/IamProblemResolver). پسوندهای type kebab-case‌اند.
 */
@Component
public class AttendanceProblemResolver {

    public ProblemDetail resolve(AttendanceError error) {
        return switch (error) {
            case AttendanceError.InvalidAttendanceDay e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-attendance-day",
                    "ثبت حضور و غیاب در این تاریخ ممکن نیست",
                    e.reason()
            );
            case AttendanceError.ClassNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "class-not-found",
                    "کلاس یافت نشد",
                    "کلاسی با شناسه " + e.classId() + " یافت نشد."
            );
            case AttendanceError.StudentNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "student-not-found",
                    "دانش‌آموز یافت نشد",
                    "دانش‌آموزی با شناسه " + e.studentId() + " یافت نشد."
            );
            case AttendanceError.SchoolNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "school-not-found",
                    "مدرسه یافت نشد",
                    "مدرسه‌ای با شناسه " + e.schoolId() + " یافت نشد."
            );
            case AttendanceError.ClassNotInCurrentYear e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "class-not-in-current-year",
                    "کلاس برای سال جاری نیست",
                    "این کلاس برای سال «" + e.classYear() + "» است و حضور و غیاب فقط برای کلاس‌های سال جاری («"
                            + e.currentYear() + "») ثبت می‌شود."
            );
            case AttendanceError.StudentNotInClass e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "student-not-in-class",
                    "دانش‌آموز عضو این کلاس نیست",
                    "دانش‌آموز " + e.studentId() + " عضو کلاس " + e.classId() + " نیست."
            );
            case AttendanceError.InvalidMark e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-attendance-mark",
                    "اطلاعات حضور و غیاب نامعتبر است",
                    e.reason()
            );
            case AttendanceError.InvalidRange e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-attendance-range",
                    "بازهٔ گزارش نامعتبر است",
                    e.reason()
            );
            case AttendanceError.NotYourClass e -> ProblemDetailFactory.problem(
                    HttpStatus.FORBIDDEN, "attendance-not-your-class",
                    "این کلاس از کلاس‌های شما نیست",
                    "فقط برای کلاسی که در آن تدریس می‌کنید می‌توانید حضور و غیاب ثبت کنید."
            );
            case AttendanceError.PastEditNotAllowed e -> ProblemDetailFactory.problem(
                    HttpStatus.FORBIDDEN, "attendance-past-edit-not-allowed",
                    "ویرایش روزهای گذشته مجاز نیست",
                    "تاریخ " + e.day() + " گذشته است. شما فقط می‌توانید حضور و غیاب امروز را ثبت یا ویرایش کنید."
            );
            case AttendanceError.NotYourChild e -> ProblemDetailFactory.problem(
                    HttpStatus.FORBIDDEN, "attendance-not-your-child",
                    "این دانش‌آموز در فهرست فرزندان شما نیست",
                    "فقط والدی که به‌عنوان سرپرست این دانش‌آموز در سامانه ثبت شده است می‌تواند دلیل غیبت را بفرستد."
            );
            case AttendanceError.InvalidExcuse e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-excuse",
                    "اطلاعات دلیل غیبت نامعتبر است",
                    e.reason()
            );
            case AttendanceError.NoAbsenceToExcuse e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "no-absence-to-excuse",
                    "غیبتی برای این تاریخ ثبت نشده است",
                    "دانش‌آموز " + e.studentId() + " در " + e.day() + " غایب ثبت نشده است."
            );
            case AttendanceError.ExcuseAlreadyDecided e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "excuse-already-decided",
                    "دلیل غیبت قبلاً بررسی شده است",
                    "دلیل غیبت با شناسهٔ " + e.excuseId() + " قبلاً تأیید یا رد شده است و دیگر نمی‌توان آن را تغییر داد."
            );
            case AttendanceError.ExcuseNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "excuse-not-found",
                    "دلیل غیبت یافت نشد",
                    "دلیل غیبت با شناسهٔ " + e.excuseId() + " یافت نشد."
            );
        };
    }
}
