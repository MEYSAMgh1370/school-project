package com.example.roshdeandishe.school.shared;

import com.example.roshdeandishe.platform.ProblemDetailFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * مدیریت اکسپشن‌های مختص ماژول school. نام Bean صریح است (مطابق همان
 * قراردادی که برای IamExceptionHandler/AcademicExceptionHandler استفاده شد)
 * تا تداخل نام Bean بین ماژول‌ها رخ ندهد.
 * <p>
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
@Component("schoolExceptionHandler")
@Order(0)
public class SchoolExceptionHandler {

    @ExceptionHandler(SchoolException.class)
    public ProblemDetail handleSchoolException(SchoolException ex) {
        return switch (ex.error()) {
            case SchoolError.SchoolNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "school-not-found",
                    "مدرسه یافت نشد",
                    "مدرسه‌ای با شناسه " + e.schoolId() + " یافت نشد."
            );
            case SchoolError.InvalidSlug e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-slug",
                    "نشانی اختصاصی نامعتبر است",
                    "نشانی «" + e.slug() + "» نامعتبر است. نشانی باید ۳ تا ۶۳ نویسه داشته باشد و فقط از حروف کوچک انگلیسی، رقم و خط تیره تشکیل شود. ابتدا و انتهای نشانی نباید خط تیره باشد."
            );
            case SchoolError.SlugAlreadyTaken e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "slug-already-taken",
                    "نشانی اختصاصی قبلاً ثبت شده است",
                    "مدرسهٔ دیگری قبلاً نشانی «" + e.slug() + "» را ثبت کرده است. نشانی دیگری انتخاب کنید."
            );
            case SchoolError.AcademicYearChanged e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "academic-year-changed",
                    "سال تحصیلی جاری تغییر کرده است",
                    "سال تحصیلی جاری مدرسه تغییر کرده است. صفحه را تازه کنید و سال تحصیلی را دوباره انتخاب کنید."
            );
            case SchoolError.AcademicYearNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "academic-year-not-found",
                    "سال تحصیلی یافت نشد",
                    "سال تحصیلی با شناسهٔ " + e.academicYearId() + " در فهرست سال‌ها نیست."
            );
            case SchoolError.InvalidSetting e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-setting",
                    "تنظیم نامعتبر است",
                    e.reason()
            );
            case SchoolError.InvalidPost e -> {
                ProblemDetail problem = ProblemDetailFactory.problem(HttpStatus.BAD_REQUEST, "invalid-school-post",
                        "اطلاعات پیام نامعتبر است", e.reason());
                problem.setProperty("field", e.field());
                yield problem;
            }
            case SchoolError.PostNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "school-post-not-found",
                    "پیام یافت نشد", "این پیام در فهرست پیام‌های مدرسه وجود ندارد."
            );
            case SchoolError.InvalidCalendarEntry e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-calendar-entry",
                    "اطلاعات مورد تقویم نامعتبر است",
                    e.reason()
            );
            case SchoolError.CalendarEntryNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "calendar-entry-not-found",
                    "مورد تقویم یافت نشد",
                    "در تقویم این مدرسه موردی با شناسهٔ " + e.entryId() + " یافت نشد."
            );
            case SchoolError.PlatformHolidayNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "platform-holiday-not-found",
                    "تعطیلی سراسری یافت نشد",
                    "تعطیلی سراسری با شناسهٔ " + e.holidayId() + " یافت نشد."
            );
            case SchoolError.InvalidYearRange e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-year-range",
                    "بازهٔ برنامهٔ سالانه نامعتبر است",
                    e.reason()
            );
            case SchoolError.AcademicYearNotAllowed e -> ProblemDetailFactory.problem(
                    HttpStatus.FORBIDDEN, "academic-year-not-allowed",
                    "دسترسی به این سال تحصیلی مجاز نیست",
                    "برای مشاهدهٔ برنامهٔ سالانهٔ سال‌های دیگر به مجوز مدیریت سال تحصیلی نیاز دارید."
            );
        };
    }
}
