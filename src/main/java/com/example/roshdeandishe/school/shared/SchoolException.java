package com.example.roshdeandishe.school.shared;

public final class SchoolException extends RuntimeException {

    private final SchoolError error;

    public SchoolException(SchoolError error) {
        super(describe(error));
        this.error = error;
    }

    public SchoolError error() {
        return error;
    }

    private static String describe(SchoolError error) {
        return switch (error) {
            case SchoolError.SchoolNotFound e -> "مدرسه‌ای با شناسه " + e.schoolId() + " یافت نشد.";
            case SchoolError.InvalidSlug e -> "نشانی اختصاصی «" + e.slug() + "» نامعتبر است.";
            case SchoolError.SlugAlreadyTaken e -> "نشانی اختصاصی «" + e.slug() + "» قبلاً ثبت شده است.";
            case SchoolError.AcademicYearChanged e -> "سال تحصیلی جاری مدرسه تغییر کرده است.";
            case SchoolError.AcademicYearNotFound e -> "سال تحصیلی با شناسهٔ " + e.academicYearId() + " یافت نشد.";
            case SchoolError.InvalidSetting e -> e.reason();
            case SchoolError.InvalidPost e -> e.reason();
            case SchoolError.PostNotFound e -> "این پیام در فهرست پیام‌های مدرسه وجود ندارد.";
            case SchoolError.InvalidCalendarEntry e -> e.reason();
            case SchoolError.CalendarEntryNotFound e -> "رویدادی با شناسه " + e.entryId() + " در تقویم یافت نشد.";
            case SchoolError.PlatformHolidayNotFound e -> "تعطیلی سراسری با شناسهٔ " + e.holidayId() + " یافت نشد.";
            case SchoolError.InvalidYearRange e -> e.reason();
            case SchoolError.AcademicYearNotAllowed e -> "دسترسی به این سال تحصیلی مجاز نیست.";
        };
    }
}
