package com.example.roshdeandishe.attendance.shared;

public final class AttendanceException extends RuntimeException {

    private final AttendanceError error;

    public AttendanceException(AttendanceError error) {
        super(describe(error));
        this.error = error;
    }

    public AttendanceError error() {
        return error;
    }

    private static String describe(AttendanceError error) {
        return switch (error) {
            case AttendanceError.InvalidAttendanceDay e -> e.reason();
            case AttendanceError.ClassNotFound e -> "کلاسی با شناسه " + e.classId() + " یافت نشد.";
            case AttendanceError.StudentNotFound e -> "دانش‌آموزی با شناسه " + e.studentId() + " یافت نشد.";
            case AttendanceError.SchoolNotFound e -> "مدرسه‌ای با شناسه " + e.schoolId() + " یافت نشد.";
            case AttendanceError.ClassNotInCurrentYear e ->
                    "کلاس " + e.classId() + " برای سال «" + e.classYear() + "» است، نه سال جاری «" + e.currentYear() + "».";
            case AttendanceError.StudentNotInClass e ->
                    "دانش‌آموز " + e.studentId() + " عضو کلاس " + e.classId() + " نیست.";
            case AttendanceError.InvalidMark e -> e.reason();
            case AttendanceError.InvalidRange e -> e.reason();
            case AttendanceError.NotYourClass e -> "کلاس " + e.classId() + " از کلاس‌های شما نیست.";
            case AttendanceError.PastEditNotAllowed e ->
                    "شما اجازهٔ ثبت یا ویرایش حضور و غیاب در تاریخ " + e.day() + " را ندارید.";
            case AttendanceError.NotYourChild e -> "دانش‌آموز " + e.studentId() + " به‌عنوان فرزند شما در سامانه ثبت نشده است.";
            case AttendanceError.InvalidExcuse e -> e.reason();
            case AttendanceError.NoAbsenceToExcuse e ->
                    "دانش‌آموز " + e.studentId() + " در تاریخ " + e.day() + " غایب ثبت نشده است.";
            case AttendanceError.ExcuseAlreadyDecided e -> "دلیل غیبت با شناسهٔ " + e.excuseId() + " قبلاً بررسی شده است.";
            case AttendanceError.ExcuseNotFound e -> "دلیل غیبت با شناسهٔ " + e.excuseId() + " یافت نشد.";
        };
    }
}
