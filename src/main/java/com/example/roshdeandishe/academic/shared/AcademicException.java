package com.example.roshdeandishe.academic.shared;

public final class AcademicException extends RuntimeException {

    private final AcademicError error;

    public AcademicException(AcademicError error) {
        super(describe(error));
        this.error = error;
    }

    public AcademicError error() {
        return error;
    }

    private static String describe(AcademicError error) {
        return switch (error) {
            case AcademicError.StudentNotFound e -> "دانش‌آموز با شناسه " + e.studentId() + " یافت نشد.";
            case AcademicError.DisciplinaryRecordNotFound e -> "سابقهٔ انضباطی درخواستی یافت نشد.";
            case AcademicError.DisciplinaryRecordChanged e -> "سابقهٔ انضباطی تغییر کرده است. نسخهٔ فعلی را بررسی کنید.";
            case AcademicError.InvalidDisciplinaryRecord e -> e.reason();
            case AcademicError.HomeworkNotFound e -> "تکلیف یا پاسخ مورد نظر یافت نشد.";
            case AcademicError.InvalidHomework e -> e.reason();
            case AcademicError.HomeworkSubmissionChanged e ->
                    "پاسخ دانش‌آموز تغییر کرده است. به فهرست پاسخ‌ها برگردید و نسخهٔ جدید را بررسی کنید.";
            case AcademicError.HomeworkClosed e -> e.reason();
            case AcademicError.HomeworkReviewNotFound e -> "درخواست بررسی تکلیف یافت نشد.";
            case AcademicError.HomeworkReviewConflict e -> e.reason();
            case AcademicError.HomeworkSelfReview e -> "نمی‌توانید دربارهٔ تکلیفی که خودتان ایجاد کرده‌اید تصمیم بگیرید.";
            case AcademicError.HomeworkAuthorIneligible e ->
                    "نویسنده دیگر مجاز به مدیریت تکالیف این کلاس نیست. دسترسی او را برقرار کنید یا درخواست را رد کنید.";
            case AcademicError.ClassNotFound e -> "کلاسی با شناسه " + e.classId() + " یافت نشد.";
            case AcademicError.GuardianNotEligible e ->
                    "کاربر " + e.guardianUserId() + " در این مدرسه عضویت فعال با نقش والد ندارد.";
            case AcademicError.StudentNotInClass e ->
                    "دانش‌آموز " + e.studentId() + " در حال حاضر عضو کلاس " + e.classId() + " نیست.";
            case AcademicError.GradingSchemeMismatch e ->
                    "شیوهٔ نمره‌دهی این کلاس " + e.expectedScheme() + " است.";
            case AcademicError.InvalidGrade e -> e.reason();
            case AcademicError.GradeNotFound e -> "نمره‌ای با شناسه " + e.gradeId() + " یافت نشد.";
            case AcademicError.CourseNotFound e -> "درسی با شناسه " + e.courseId() + " یافت نشد.";
            case AcademicError.CourseNotForClass e ->
                    "درس " + e.courseId() + " برای پایهٔ کلاس " + e.classId() + " تعریف نشده است.";
            case AcademicError.AcademicYearNotAllowed e ->
                    "شما اجازهٔ مشاهدهٔ اطلاعات سال تحصیلی درخواستی («" + e.academicYear() + "») را ندارید.";
            case AcademicError.CourseNotValidForYear e ->
                    "درس " + e.courseId() + " برای سال «" + e.academicYear() + "» معتبر نیست.";
            case AcademicError.CourseNotGradable e -> "درس " + e.courseId() + " در کارنامه درج نمی‌شود و نمی‌توان برای آن نمره ثبت کرد.";
            case AcademicError.InvalidAcademicYear e -> "سال تحصیلی «" + e.academicYear() + "» در فهرست سال‌ها نیست.";
            case AcademicError.YearNotChosen e -> "مدرسه " + e.schoolId() + " هنوز سال تحصیلی جاری را انتخاب نکرده است.";
            case AcademicError.InvalidRollover e -> e.reason();
            case AcademicError.ClassNotInYear e ->
                    "کلاس " + e.classId() + " برای سال «" + e.classYear() + "» است، نه «" + e.expectedYear() + "».";
            case AcademicError.ClassGradeMismatch e ->
                    "کلاس " + e.classId() + " برای پایهٔ " + e.classGrade() + " است، اما پایهٔ دانش‌آموز " + e.expectedGrade() + " است.";
            case AcademicError.InvalidTrack e ->
                    "رشتهٔ «" + e.track() + "» نامعتبر است. یکی از رشته‌های ریاضی، تجربی یا انسانی را انتخاب کنید.";
            case AcademicError.TrackNeedsCurrentYear e ->
                    "مدرسه سال تحصیلی جاری ندارد و رشته را نمی‌توان ذخیره کرد.";
            case AcademicError.StudentNotEnrolledInYear e ->
                    "دانش‌آموز " + e.studentId() + " در سال تحصیلی «" + e.academicYear() + "» ثبت‌نام نشده است.";
            case AcademicError.NoAcademicYearForDate e ->
                    "تاریخ " + e.date() + " در محدودهٔ هیچ سال تحصیلی تعریف‌شده‌ای نیست.";
            case AcademicError.NoCurrentAcademicYear e ->
                    "مدرسه سال تحصیلی جاری ندارد؛ سال تحصیلی را مشخص کنید.";
            case AcademicError.PromotionRunNotFound e -> "نوبت ارتقا با شناسهٔ " + e.runId() + " یافت نشد.";
            case AcademicError.PromotionRunNotUndoable e -> e.reason();
            case AcademicError.PeriodNotFound e -> "زنگی با شناسه " + e.periodId() + " یافت نشد.";
            case AcademicError.InvalidPeriod e -> e.reason();
            case AcademicError.PeriodOverlaps e -> "زنگ با زنگ " + e.otherPeriodId() + " هم‌پوشانی دارد.";
            case AcademicError.PeriodHasEntries e -> "زنگ " + e.periodId() + " در برنامهٔ کلاسی استفاده شده است و نمی‌توان آن را حذف کرد.";
            case AcademicError.ActivityNotFound e -> "فعالیتی با شناسه " + e.activityId() + " یافت نشد.";
            case AcademicError.ActivityNameTaken e -> "فعالیتی با نام «" + e.name() + "» قبلاً ثبت شده است.";
            case AcademicError.ActivityNotEditable e -> "فعالیت " + e.activityId() + " فعالیت پیش‌فرض سامانه است و نمی‌توان آن را تغییر داد.";
            case AcademicError.ActivityInUse e -> "فعالیت " + e.activityId() + " در برنامه به کار رفته و حذف نمی‌شود.";
            case AcademicError.InvalidTimetableEntry e -> e.reason();
            case AcademicError.TeacherNotEligible e ->
                    "کاربر " + e.teacherUserId() + " در این مدرسه عضویت فعال با نقش معلم ندارد.";
            case AcademicError.TeacherDoubleBooked e ->
                    "معلم " + e.teacherUserId() + " در همین روز و زنگ کلاس دیگری دارد.";
            case AcademicError.SchoolNotFound e -> "مدرسه‌ای با شناسه " + e.schoolId() + " یافت نشد.";
            case AcademicError.InvalidGradeLevel e -> "پایهٔ " + e.gradeLevel() + " خارج از محدودهٔ پایه‌های این مدرسه ("
                    + e.minGrade() + " تا " + e.maxGrade() + ") است.";
            case AcademicError.InvalidCourse e -> e.reason();
            case AcademicError.InvalidCourseGradeLevel e -> "پایهٔ درس باید بین ۱ تا ۱۲ باشد. پایهٔ واردشده: " + e.gradeLevel() + ".";
        };
    }
}
