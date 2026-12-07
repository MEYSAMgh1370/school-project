package com.example.roshdeandishe.notification.internal;

import com.example.roshdeandishe.studentview.TodayAttendance;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * همه‌ی متن‌های رو به کاربرِ ربات بله (دکمه‌ها و پیام‌ها) یک‌جا، تا بعد از آزمون کاربری یا A/B بدون دست‌زدن به
 * منطق قابل تنظیم باشند. فقط ثابت یا ساخت رشته؛ بدون منطق.
 */
final class BotTexts {

    private BotTexts() {
    }

    static final String BTN_ATTENDANCE_TODAY = "حضور امروز";
    static final String BTN_ATTENDANCE_SUMMARY = "غیبت‌ها";
    static final String BTN_GRADES = "نمره‌ها";
    static final String BTN_EXAMS = "امتحان‌ها";
    static final String BTN_TIMETABLE_TODAY = "برنامه‌ی امروز";
    static final String BTN_INVOICES = "شهریه";
    static final String BTN_TEACHER_TODAY = "کلاس‌های امروز من";
    static final String BTN_TEACHER_ROLL = "حضور و غیاب مانده";
    static final String BTN_EVENTS = "رویدادهای نزدیک";
    static final String BTN_ADMIN_GRADE_ABOVE = "دانش‌آموزان بالای نمره";
    static final String BTN_HELP = "راهنما";

    /** lastError ربات مدرسه وقتی بله توکن را رد کرد (HTTP 401). */
    static final String BOT_TOKEN_INVALID = "بله دیگر توکن ربات را نمی‌پذیرد";

    static final String UNKNOWN_TEXT = "متوجه نشدم. لطفاً از دکمه‌های پایین انتخاب کنید.";
    static final String NOT_AVAILABLE = "این مورد برای شما در دسترس نیست.";

    /** کاربر عضویت فعال دارد ولی تنظیمات بات مدرسه‌هایش (خاموش یا نقش مجاز) اجازه نمی‌دهد. */
    static final String BOT_DISABLED_FOR_SCHOOL = "پرسش و پاسخ ربات برای مدرسه یا نقش شما فعال نیست.";
    static final String CHOOSE_STUDENT = "برای کدام دانش‌آموز؟";
    static final String CHOOSE_SCHOOL = "برای کدام مدرسه؟";
    static final String CHOOSE_GRADE = "برای کدام پایه؟";
    static final String CHOOSE_THRESHOLD = "نمره‌ی بالاتر از چند؟";
    static final String ADMIN_GRADE_NOT_IN_SCHOOL = "این پایه در سال جاری کلاسی ندارد؛ یکی از پایه‌های زیر را انتخاب کنید:";
    static final String ADMIN_NO_YEAR = "سال تحصیلی جاری تنظیم نشده است.";
    static final String ADMIN_NO_CLASSES = "برای سال جاری کلاسی ثبت نشده است.";
    static final String ADMIN_DESCRIPTIVE = "این پایه ارزشیابی توصیفی دارد و نمره‌ی عددی ندارد.";
    static final String ADMIN_NONE_ABOVE = "هیچ دانش‌آموزی بالای این نمره نیست.";
    static final String ADMIN_SHOW_DETAILS = "نمایش جزئیات";
    static final String ADMIN_PREVIOUS_DETAILS = "صفحه‌ی قبل";
    static final String ADMIN_NEXT_DETAILS = "صفحه‌ی بعد";

    static final String LABEL_GRADE_LEVEL = "[پایه]";
    static final String LABEL_GRADE_THRESHOLD = "[نمره]";

    static String gradeName(int grade) {
        return "پایه‌ی " + PersianText.GRADE_ORDINALS.get(grade - 1);
    }

    static String thresholdChoice(BigDecimal threshold) {
        return "بالای " + PersianText.localize(threshold.stripTrailingZeros().toPlainString());
    }

    static String adminGradeSummary(int grade, BigDecimal threshold, String year, long total) {
        return "%s، نمره‌ی %s (سال %s): %s دانش‌آموز".formatted(
                gradeName(grade), thresholdChoice(threshold), PersianText.localize(year), PersianText.digits(total));
    }

    static String adminClassCount(String name, String section, long count) {
        String label = section == null || section.isBlank() ? name : name + " " + section;
        return "کلاس %s: %s نفر".formatted(label, PersianText.digits(count));
    }

    static String adminStudentScore(String name, BigDecimal score) {
        return "- %s: %s".formatted(name, PersianText.localize(score.stripTrailingZeros().toPlainString()));
    }

    // ---- متن آزاد (مسیریاب مدل زبانی) ----

    /** سقف روزانه‌ی پرسش‌های متن آزاد پر شده است. */
    static final String LLM_LIMIT_REACHED = "به حد مجاز پرسش‌های متنی امروز رسیده‌اید. می‌توانید از دکمه‌های پایین استفاده کنید.";
    /** برچسبِ ثبت‌نامِ خودِ کاربر در متنِ شبه‌نام‌شده‌ای که به مدل می‌رود. */
    static final String LABEL_SELF = "[خودم]";
    /** برچسبِ نامِ مدرسه در متنِ شبه‌نام‌شده. */
    static final String LABEL_SCHOOL = "[مدرسه]";

    /** برچسبِ فرزندِ شماره‌ی n به ترتیبِ SubjectResolver، با رقم فارسی: «[فرزند_۱]». */
    static String wardLabel(int n) {
        return "[فرزند_" + PersianText.digits(n) + "]";
    }

    static final String WELCOME_TEXT = """
            به ربات رشد اندیشه خوش آمدید!

            برای اتصال حساب خود به ربات، شماره‌ای را که در بخش «شماره تلفن» پیشخوان \
            رشد اندیشه ذخیره کرده‌اید، با دکمهٔ «اشتراک‌گذاری شماره تلفن» بفرستید.""";

    static final String NOT_LINKED_TEXT = "حساب شما هنوز به ربات متصل نیست. برای شروع اتصال، /start را بفرستید.";

    /** راهنما فقط مواردی را می‌گوید که منوی همین کاربر دارد (رجوع به BotRouter.help). */
    static final String HELP_HEADER = "از دکمه‌های پایین انتخاب کنید:";
    static final String HELP_NOTHING_AVAILABLE = "فعلاً گزینه‌ای برای پرسش دربارهٔ اطلاعات مدرسه در دسترس شما نیست.";
    static final String HELP_COMMANDS_HEADER = "این عبارت‌ها را هم می‌توانید بنویسید:";
    static final String HELP_STUDENT = "وضعیت دانش‌آموز";
    static final String HELP_INVOICES = "وضعیت مالی فرزندان";
    static final String HELP_TEACHER = "برنامه و وضعیت حضور و غیاب کلاس‌های شما";
    static final String HELP_EVENTS = "رویدادهای مدرسه";
    static final String HELP_ADMIN = "ویژه‌ی مدیر: دانش‌آموزانِ یک پایه با نمره‌ی بالاتر از یک حد";
    static final String HELP_MY_SCHOOLS = "فهرست مدرسه‌ها و نقش‌های شما";
    static final String HELP_MY_WARDS = "فهرست فرزندان ثبت‌شدهٔ شما و وضعیت مالی هر کدام";

    /** یک سطرِ راهنما: «الف»، «ب» و «ج» - توضیح. */
    static String helpLine(List<String> labels, String description) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < labels.size(); i++) {
            if (i > 0) {
                sb.append(i == labels.size() - 1 ? " و " : "، ");
            }
            sb.append('«').append(labels.get(i)).append('»');
        }
        return sb.append(" - ").append(description).toString();
    }

    /** برچسب دکمه‌ی انتخابِ دانش‌آموز وقتی چند گزینه هست: «نام — مدرسه». */
    static String studentChoice(String name, String schoolName) {
        return name + " — " + schoolName;
    }

    /** برچسب فرمان‌های متنی (علاوه بر BTN_HELP). */
    static final String CMD_MY_SCHOOLS = "مدرسه‌های من";
    static final String CMD_MY_WARDS = "فرزندان من";

    static final String CONTACT_NOT_MATCHED =
            "این شماره برای هیچ حسابی در رشد اندیشه ثبت نشده است. " +
            "در بخش «شماره تلفن» پیشخوان رشد اندیشه همین شماره را ذخیره کنید و دوباره آن را بفرستید.";

    static final String CONTACT_NOT_OWN =
            "شمارهٔ خودتان را با دکمهٔ «اشتراک‌گذاری شماره تلفن» بفرستید. " +
            "شماره‌ی شخص دیگری پذیرفته نمی‌شود.";
    /** لینک‌کردن در ربات یک مدرسه، برای کسی که عضو فعال آن مدرسه نیست. */
    static final String NOT_A_MEMBER = "شما عضو این مدرسه نیستید.";
    static final String PRIVATE_CHAT_ONLY = "این ربات فقط در گفت‌وگوی خصوصی کار می‌کند.";

    static final String NO_MEMBERSHIPS = "شما در حال حاضر عضو هیچ مدرسه‌ای نیستید.";
    static final String MEMBERSHIPS_HEADER = "مدرسه‌ها و نقش‌های شما:\n";
    static final String NOT_A_PARENT = "نقش والد برای شما در هیچ مدرسه‌ای فعال نیست.";
    static final String NO_WARDS = "هنوز هیچ دانش‌آموزی به‌عنوان فرزند شما در سامانه ثبت نشده است.";

    private static final Map<String, String> ROLE_LABELS = Map.of(
            "STUDENT", "دانش‌آموز",
            "TEACHER", "معلم",
            "PARENT", "والد",
            "SCHOOL_ADMIN", "مدیر مدرسه",
            "FINANCE_ADMIN", "مدیر مالی"
    );

    /** پیام موفقیتِ اتصال حساب. */
    static String linkSuccess(String fullName) {
        return fullName + " عزیز، حساب شما به ربات متصل شد. برای دیدن راهنما، «راهنما» را بزنید.";
    }

    /** نام جایگزین وقتی مدرسه پیدا نشود. */
    static String schoolFallback(Long schoolId) {
        return "مدرسه #" + schoolId;
    }

    /** نام جایگزین وقتی نام دانش‌آموز پیدا نشود. */
    static String studentFallback(Long userId) {
        return "دانش‌آموز #" + userId;
    }

    /** برچسب نقش؛ کد ناشناخته همان‌طور برمی‌گردد. */
    static String roleLabel(String roleCode) {
        return ROLE_LABELS.getOrDefault(roleCode, roleCode);
    }

    /** یک خط از فهرست مدرسه‌ها و نقش‌ها (با newline پایانی). */
    static String membershipLine(String schoolName, String roleCode) {
        return "- " + schoolName + " (" + roleLabel(roleCode) + ")\n";
    }

    /** یک خط از فهرست فرزندان (با newline پایانی). */
    static String wardLine(String studentName, String schoolName, long invoiceCount) {
        return "- " + studentName + " (" + schoolName + "): " + invoiceCount + " فاکتور صادر شده است\n";
    }

    // ---- پاسخ‌ها ----

    static final String ATTENDANCE_UNAVAILABLE = "اطلاعات حضور و غیاب در دسترس نیست.";
    static final String ATTENDANCE_PENDING = "حضور و غیاب امروز هنوز ثبت نشده است.";
    static final String NOT_SCHOOL_DAY = "امروز روز درسی نیست.";
    static final String ATTENDANCE_SUMMARY_NOTE = " (سال تحصیلی جاری، فقط روزهایی که حضور و غیاب ثبت شده است)";
    static final String GRADES_EMPTY = "هنوز نمره‌ای ثبت نشده است.";
    static final String GRADES_UNAVAILABLE = "نمره‌ها در دسترس نیست.";
    static final String EXAMS_EMPTY = "آزمونی در پیش نیست.";
    static final String EXAMS_UNAVAILABLE = "اطلاعات آزمون‌ها در دسترس نیست.";
    static final String HOLIDAY_TODAY = "امروز تعطیل است.";
    static final String TIMETABLE_EMPTY = "امروز کلاسی ثبت نشده است.";
    static final String TIMETABLE_NO_CLASS = "کلاسی برای این دانش‌آموز ثبت نشده است.";
    static final String TIMETABLE_UNAVAILABLE = "برنامه‌ی امروز در دسترس نیست.";
    static final String INVOICES_NONE = "فاکتور پرداخت‌نشده‌ای وجود ندارد.";
    static final String INVOICES_UNAVAILABLE = "اطلاعات شهریه در دسترس نیست.";
    static final String ROLL_ALL_DONE = "حضور و غیاب همهٔ کلاس‌های امروز ثبت شده است.";
    static final String ROLL_UNAVAILABLE = "وضعیت حضور و غیاب کلاس‌ها در دسترس نیست.";
    static final String EVENTS_NONE = "رویداد نزدیکی برای نمایش وجود ندارد.";
    static final String EVENTS_UNAVAILABLE = "رویدادهای مدرسه در دسترس نیست.";
    static final String NO_SUBJECT = "—";
    private static final String DASH = " — ";

    /** خط اولِ پاسخ دانش‌آموز: «نام — مدرسه». */
    static String studentHeader(String studentName, String schoolName) {
        return "«" + studentName + DASH + schoolName + "»";
    }

    /** خط اولِ پاسخ مدرسه‌محور: «مدرسه». */
    static String schoolHeader(String schoolName) {
        return "«" + schoolName + "»";
    }

    /** پاسخ وضعیت حضور امروز؛ {@code own} یعنی ثبت‌نام خودِ کاربر (دوم‌شخص مفرد). */
    static String attendanceToday(TodayAttendance state, boolean own) {
        return switch (state) {
            case PRESENT -> own ? "امروز حاضر بودید." : "امروز حاضر بود.";
            case LATE -> own ? "امروز با تأخیر آمدید." : "امروز با تأخیر آمد.";
            case ABSENT -> own ? "امروز غایب بودید." : "امروز غایب بود.";
            case ABSENT_EXCUSED -> own ? "غیبت امروز شما موجه ثبت شده است." : "غیبت امروز او موجه ثبت شده است.";
            case PENDING -> ATTENDANCE_PENDING;
            case NOT_SCHOOL_DAY -> NOT_SCHOOL_DAY;
            default -> ATTENDANCE_UNAVAILABLE;
        };
    }

    /** خلاصه‌ی غیبت‌ها. */
    static String attendanceSummary(int absent, int excused, int late) {
        return "غیبت غیرموجه: " + PersianText.digits(absent) + DASH + "غیبت موجه: " + PersianText.digits(excused)
                + DASH + "تأخیر: " + PersianText.digits(late) + ATTENDANCE_SUMMARY_NOTE;
    }

    /** یک خط نمره: «ریاضی — نوبت اول: ۱۸٫۵» (نوبت خالی حذف می‌شود). */
    static String gradeLine(String subject, String term, String value) {
        String head = term == null || term.isBlank() ? subject : subject + DASH + term;
        return head + ": " + PersianText.localize(value);
    }

    /** یک خط امتحان: «آزمون هفتگی — ۱۴ مهر ۱۴۰۵». */
    static String examLine(String title, String when) {
        return title + DASH + when;
    }

    /** ساعت به‌صورت «۸:۰۰». */
    static String clock(java.time.LocalTime time) {
        return PersianText.digits(time.getHour()) + ":" + PersianText.digits(time.getMinute() / 10)
                + PersianText.digits(time.getMinute() % 10);
    }

    /** یک خط برنامه: «زنگ ۱ (۸:۰۰ تا ۸:۴۵): ریاضی» و برای معلم «… — کلاس». */
    static String timetableLine(int position, java.time.LocalTime start, java.time.LocalTime end,
                                String subject, String className) {
        String line = "زنگ " + PersianText.digits(position) + " (" + clock(start) + " تا " + clock(end) + "): " + subject;
        return className == null || className.isBlank() ? line : line + DASH + className;
    }

    /** «مانده‌ی کل: X». */
    static String invoiceTotal(String amount) {
        return "مجموع مبلغ قابل پرداخت: " + amount;
    }

    /** «سررسید گذشته: N فاکتور». */
    static String invoicesOverdue(long count) {
        return "تعداد فاکتورهای با سررسید گذشته: " + PersianText.digits(count);
    }

    /** «قسط بعدی: Y تا ۲۰ آبان ۱۴۰۵». */
    static String nextInstallment(String amount, String date) {
        return "قسط بعدی: " + amount + "، سررسید " + date;
    }

    /** «حضور و غیاب این کلاس‌ها هنوز ثبت نشده: …». */
    static String rollPending(java.util.List<String> classNames) {
        return "حضور و غیاب این کلاس‌ها هنوز ثبت نشده است: " + String.join("، ", classNames);
    }

    /** یک خط رویداد: «جشن شروع سال — ۱ مهر ۱۴۰۵ (۳ روز دیگر)». */
    static String eventLine(String title, String date, long daysLeft) {
        String when = daysLeft <= 0 ? "امروز" : daysLeft == 1 ? "فردا" : PersianText.digits(daysLeft) + " روز دیگر";
        return title + DASH + date + " (" + when + ")";
    }
}
