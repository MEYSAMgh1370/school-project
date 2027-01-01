package com.example.roshdeandishe.web.model;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * منبع واحدِ لینک‌های صفحه‌های مدیریتی: هم سایدبارِ {@code layout/navbar.jte}
 * و هم کارت‌های «دسترسی سریع» پیشخوان از همین فهرست رندر می‌شوند، تا لینک
 * جدید فقط یک‌جا اضافه شود و دو فهرست ناهماهنگ نشوند (UX_ROADMAP.md §2:
 * هیچ URL یتیمی وجود ندارد - هر صفحه‌ی مدیریتیِ جدید همین‌جا ثبت می‌شود).
 * <p>
 * نقش‌ها فقط تعیین‌کننده‌ی <b>نمایش</b> هستند (نقشِ انتخاب‌شده در سوییچر،
 * client-side)؛ کنترل دسترسی همیشه سمت سرور می‌ماند و همه‌ی نقش‌های فعال را
 * چک می‌کند (CLAUDE.md بند ۱۱ سؤال ۲). کدهای نقش مثل {@link RoleLabels}
 * literal هستند. داده ثابت است و per-request نیست، پس template آن را مستقیم
 * صدا می‌زند و هیچ page controllerی لازم نیست چیزی به مدل اضافه کند.
 */
public final class NavCatalog {

    private static final String ADMIN = "SCHOOL_ADMIN";
    private static final String TEACHER = "TEACHER";
    private static final String STUDENT = "STUDENT";
    private static final String PARENT = "PARENT";
    private static final String FINANCE = "FINANCE_ADMIN";

    /** نقش‌های سیستمی: کارتِ «دسترسی سریع» برایشان فقط بر اساس نقش است، نه Permission (فقط نقش سفارشی Permission-محور است). */
    private static final List<String> SYSTEM_ROLES = List.of(ADMIN, TEACHER, STUDENT, PARENT, FINANCE);

    private static final List<Group> GROUPS = List.of(
            new Group("management", "مدیریت و کاربران", List.of(
                    new Link("/people", "اعضای مدرسه", "افزودن و مدیریت اعضای مدرسه",
                            List.of(ADMIN), List.of(ADMIN)).withPermissions("MEMBERSHIP_MANAGE").withIcon("people"),
                    new Link("/roles", "نقش‌ها و دسترسی‌ها", "تعریف نقش‌ها و مجوزهای هر نقش",
                            List.of(ADMIN), List.of()).withPermissions("ROLE_MANAGE").withIcon("people"),
                    new Link("/approval-queue", "صف تأیید", "بررسی تکالیف در انتظار انتشار و مشاهدهٔ سابقهٔ تصمیم‌ها",
                            List.of(ADMIN), List.of(ADMIN)).withPermissions("APPROVAL_QUEUE_MANAGE").withIcon("check"))),
            new Group("education", "آموزش و کلاس‌ها", List.of(
                    new Link("/classes", "کلاس‌ها", "کلاس‌ها و ثبت‌نام دانش‌آموزان",
                            List.of(ADMIN, TEACHER), List.of(ADMIN, TEACHER)).withPermissions("CLASS_VIEW").withIcon("class"),
                    new Link("/students", "دانش‌آموزان", "فهرست دانش‌آموزان مدرسه",
                            List.of(ADMIN, TEACHER), List.of(ADMIN, TEACHER)).withPermissions("STUDENT_ENROLL", "STUDENT_VIEW").withIcon("people"),
                    new Link("/grades", "دفتر نمرات", "ثبت و مرور نمره‌ها",
                            List.of(ADMIN, TEACHER), List.of(ADMIN, TEACHER)).withPermissions("GRADES_EDIT", "CLASS_VIEW").withIcon("grades").as(Tier.FEATURED),
                    new Link("/my-grades", "نمره‌های من", "نمره‌های شما",
                            List.of(STUDENT, PARENT), List.of(STUDENT, PARENT)).withIcon("grades"),
                    // ثبت: «یکی از دو مجوز» (معلم ATTENDANCE_RECORD، مدیر ATTENDANCE_RECORD_ANY)
                    new Link("/attendance", "حضور و غیاب", "ثبت حضور و غیاب کلاس‌ها",
                            List.of(ADMIN, TEACHER), List.of(ADMIN, TEACHER))
                            .withPermissions("ATTENDANCE_RECORD").orPermissions("ATTENDANCE_RECORD_ANY").withIcon("check"),
                    // خودسرویسِ حضور و غیاب: دانش‌آموز غیبت/تأخیرِ خودش را می‌بیند و والد برای فرزندش عذر می‌فرستد
                    new Link("/my-attendance", "غیبت‌های من", "مشاهدهٔ غیبت و تأخیر و ارسال دلیل غیبت فرزندان",
                            List.of(STUDENT, PARENT), List.of(STUDENT, PARENT)).withIcon("check"),
                    new Link("/attendance/report", "گزارش حضور و غیاب", "فهرست غایبان و گزارش حضور و غیاب در بازهٔ زمانی",
                            List.of(ADMIN), List.of(ADMIN)).withPermissions("ATTENDANCE_VIEW_ALL").withIcon("check"),
                    new Link("/disciplinary-records", "مدیریت سوابق انضباطی", "ثبت و اصلاح سوابق انضباطی دانش‌آموزان",
                            List.of(ADMIN), List.of(ADMIN)).withPermissions("DISCIPLINE_MANAGE").withIcon("exam"),
                    new Link("/my-disciplinary-records", "سوابق انضباطی", "مشاهدهٔ سوابق نهایی‌شدهٔ دانش‌آموز",
                            List.of(STUDENT, PARENT), List.of()).withIcon("exam"),
                    new Link("/timetable", "برنامه‌ی کلاسی", "زنگ‌ها و برنامهٔ هفتگی کلاس‌ها",
                            List.of(ADMIN), List.of(ADMIN)).withPermissions("TIMETABLE_MANAGE").withIcon("calendar").as(Tier.CARD),
                    new Link("/my-timetable", "برنامه‌ی کلاسی من", "برنامهٔ هفتگی کلاس‌های شما",
                            List.of(STUDENT, PARENT, TEACHER), List.of(STUDENT, PARENT, TEACHER)).withIcon("calendar"),
                    new Link("/homework", "تکالیف کلاسی", "انتشار تکلیف و ارسال بازخورد برای دانش‌آموزان",
                            List.of(TEACHER), List.of(TEACHER)).withPermissions("HOMEWORK_MANAGE").withIcon("exam"),
                    new Link("/my-homework", "تکالیف درسی من", "ارسال پاسخ تکالیف و مشاهدهٔ بازخورد معلم",
                            List.of(STUDENT), List.of(STUDENT)).withIcon("exam"),
                    // خواندنِ برنامه‌ی سالانه برای همه‌ی عضوها آزاد است (بدون Permission)؛ افزودن/حذف با YEARLY_PLAN_MANAGE
                    // روی REST چک می‌شود و کنترل‌ها پنهان نمی‌شوند (UX_ROADMAP §3)
                    new Link("/yearly-plan", "برنامه‌ی سالانه", "رویدادهای مدرسه و تعطیلی‌های سراسری سال تحصیلی",
                            List.of(ADMIN, TEACHER, STUDENT, PARENT), List.of(ADMIN)).withIcon("calendar"))),
            new Group("assessment", "آزمون و محتوا", List.of(
                    new Link("/curriculum", "سرفصل‌ها و بانک سؤال", "سرفصل‌های درسی و بانک سؤال",
                            List.of(ADMIN, TEACHER), List.of(ADMIN)).withPermissions("CURRICULUM_VIEW").withIcon("class"),
                    new Link("/exams", "آزمون‌ها", "ساخت و پیگیری آزمون‌ها",
                            List.of(ADMIN, TEACHER), List.of(ADMIN, TEACHER)).withPermissions("EXAM_VIEW").withIcon("exam").as(Tier.CARD),
                    new Link("/my-exams", "آزمون‌های من", "مشاهدهٔ آزمون‌ها و نتایج شما",
                            List.of(STUDENT), List.of(STUDENT)).withIcon("exam"),
                    new Link("/question-box", "باکس سؤالات", "مدیریت سؤال‌های چهارگزینه‌ای و تشریحی و تصاویر آن‌ها",
                            List.of(ADMIN, TEACHER), List.of(ADMIN, TEACHER)).withPermissions("QUESTION_BOX_MANAGE").withIcon("exam"),
                    new Link("/question-sheets", "برگه‌های سؤال", "ساخت و چاپ برگهٔ سؤال با سربرگ",
                            List.of(ADMIN, TEACHER), List.of(ADMIN)).withPermissions("QUESTION_BOX_MANAGE").withIcon("exam"),
                    new Link("/study-plans", "برنامه‌های مطالعه", "مدیریت برنامه‌های مطالعه و بازه‌های مطالعهٔ دانش‌آموزان",
                            List.of(ADMIN, TEACHER), List.of(ADMIN)).withPermissions("STUDYPLAN_VIEW").withIcon("calendar"),
                    new Link("/my-study-plan", "برنامه‌ی مطالعه‌ی من", "برنامه و زمان‌بندی مطالعهٔ شما",
                            List.of(STUDENT), List.of(STUDENT)).withIcon("calendar"),
                    new Link("/surveys", "نظرسنجی‌ها", "شرکت در نظرسنجی‌های مدرسه",
                            SYSTEM_ROLES, List.of()).withVisibility(Visibility.ALL_SCHOOL_ROLES).withIcon("check"),
                    new Link("/manage-surveys", "مدیریت نظرسنجی‌ها", "انتشار نظرسنجی و بررسی نتایج و گزارش‌ها",
                            List.of(ADMIN), List.of(ADMIN)).withPermissions("SURVEY_MANAGE").withIcon("check"),
                    new Link("/question-reports", "گزارش‌های سؤال", "بررسی مشکلات گزارش‌شده دربارهٔ سؤال‌ها",
                            List.of(ADMIN, TEACHER), List.of()).withPermissions("CURRICULUM_VIEW").withIcon("class"))),
            new Group("finance", "امور مالی و حسابداری", List.of(
                    new Link("/finance", "امور مالی", "شهریه، پرداخت‌ها و فاکتورها",
                            List.of(ADMIN, FINANCE), List.of(ADMIN, FINANCE)).withPermissions("FINANCE_MANAGE", "FINANCE_VIEW")
                            // نقشِ سفارشیِ فقط‌خواندنی (finance-view-all-permission.md)
                            .orPermissions("FINANCE_VIEW", "FINANCE_VIEW_ALL").withIcon("finance"),
                    new Link("/expenses", "هزینه‌ها", "ثبت و پیگیری هزینه‌ها",
                            List.of(ADMIN, FINANCE), List.of(ADMIN, FINANCE)).withPermissions("EXPENSE_VIEW").withIcon("finance"),
                    new Link("/my-invoices", "فاکتورهای من", "شهریه و پرداخت‌های شما",
                            List.of(STUDENT, PARENT), List.of(STUDENT, PARENT)).withIcon("finance"),
                    // فقط‌خواندنی؛ API آن FINANCE_MANAGE می‌خواهد. بدون کارتِ «دسترسی سریع»
                    new Link("/finance-audit", "سابقه‌ی تغییرات مالی", "مشاهدهٔ تغییرات مالی، زمان و ثبت‌کنندهٔ هر تغییر",
                            List.of(ADMIN, FINANCE), List.of()).withPermissions("FINANCE_MANAGE").withIcon("finance"))),
            new Group("school", "تقویم و سامانه", List.of(
                    new Link("/calendar", "تقویم مدرسه", "ثبت روزهای تعطیل مدرسه",
                            List.of(ADMIN), List.of(ADMIN)).withPermissions("CALENDAR_MANAGE").withIcon("calendar"),
                    new Link("/school-portal", "صفحهٔ عمومی مدرسه", "ویرایش و انتشار اطلاعات عمومی",
                            List.of(ADMIN), List.of(ADMIN)).withPermissions("SCHOOL_PORTAL_MANAGE")
                            .withVisibility(Visibility.LISTED_ROLES).withIcon("class"),
                    // هر بخشِ صفحه را دارنده‌ی مجوزِ خودش می‌بیند (سال، اقساط، گیرندگان یادآوری، بات): «یکی از چهار مجوز»
                    new Link("/settings", "تنظیمات مدرسه", "سال تحصیلی، اقساط، یادآوری‌ها و ربات بله",
                            List.of(ADMIN, FINANCE), List.of(ADMIN)).withPermissions("ACADEMIC_YEAR_MANAGE")
                            .orPermissions("FINANCE_MANAGE").orPermissions("YEARLY_PLAN_MANAGE")
                            .orPermissions("SCHOOL_SETTINGS_MANAGE").withIcon("calendar"),
                    new Link("/promotion", "ارتقای پایه", "ارتقای دانش‌آموزان به سال تحصیلی جدید و تعیین کلاس مقصد",
                            List.of(ADMIN), List.of()).withPermissions("ACADEMIC_YEAR_MANAGE").withIcon("class"),
                    new Link("/school-feed", "اطلاعیه‌ها و استوری‌ها", "پیام‌های تازهٔ مدرسه",
                            SYSTEM_ROLES, List.of()).withVisibility(Visibility.ALL_SCHOOL_ROLES).withIcon("bell"),
                    new Link("/school-posts", "انتشار پیام‌های مدرسه", "انتشار اطلاعیه و استوری برای اعضای مدرسه",
                            List.of(ADMIN), List.of(ADMIN)).withPermissions("SCHOOL_POST_MANAGE").withIcon("share"),
                    new Link("/bale-bot", "ربات بلهٔ مدرسه", "ثبت، تغییر توکن و حذف ربات اختصاصی مدرسه",
                            List.of(ADMIN), List.of()).withPermissions("BALE_BOT_MANAGE").withIcon("share"),
                    new Link("/manage-counseling", "مدیریت جلسات مشاوره", "رزرو و تغییر زمان جلسات مشاوره",
                            List.of(ADMIN), List.of(ADMIN)).withPermissions("COUNSELING_SCHEDULE_MANAGE").withIcon("calendar"),
                    new Link("/my-counseling", "جلسات مشاورهٔ من", "مشاهدهٔ زمان و وضعیت جلسات مشاوره",
                            List.of(STUDENT, PARENT), List.of()).withIcon("calendar"),
                    new Link("/counseling-notes", "یادداشت‌های مشاوره", "مشاهده و ثبت یادداشت جلسات واگذارشده",
                            List.of(), List.of()).withPermissions("COUNSELING_NOTES_MANAGE").withIcon("exam"),
                    new Link("/manage-transport", "سرویس مدرسه", "ثبت سوار و پیاده شدن و بررسی سابقهٔ اصلاحات",
                            List.of(ADMIN), List.of(ADMIN)).withPermissions("TRANSPORT_CHECK_IN_MANAGE").withIcon("check"),
                    new Link("/manage-extra-classes", "مدیریت کلاس‌های تکمیلی", "برنامه‌ریزی و لغو جلسه‌های تکمیلی",
                            List.of(ADMIN), List.of(ADMIN)).withPermissions("EXTRA_CLASS_MANAGE").withIcon("calendar"),
                    new Link("/my-extra-classes", "کلاس‌های تکمیلی من", "مشاهدهٔ زمان و وضعیت جلسه‌های تکمیلی",
                            List.of(TEACHER, STUDENT, PARENT), List.of()).withPermissions("TIMETABLE_ASSIGNABLE").withIcon("calendar"),
                    new Link("/support-tickets", "درخواست‌های پشتیبانی من", "ارسال درخواست به مدرسه و پیگیری پاسخ‌ها",
                            SYSTEM_ROLES, List.of()).withVisibility(Visibility.ALL_SCHOOL_ROLES).withIcon("share"),
                    new Link("/manage-support-tickets", "مدیریت درخواست‌های پشتیبانی", "پاسخ‌گویی به درخواست‌های اعضای مدرسه",
                            List.of(ADMIN), List.of(ADMIN)).withPermissions("SUPPORT_TICKET_MANAGE").withIcon("share"))));

    private NavCatalog() {
    }

    /**
     * جایگاهِ یک لینک در پیشخوان (DESIGN.md §5a): یک کارتِ تمام‌عرض، کارت‌های نیم‌عرض،
     * و بقیه ردیف‌های فهرست. جایگاه ثابت و مستقل از نقش است چون نقشِ انتخاب‌شده
     * client-side عوض می‌شود و چیدمان باید با هر زیرمجموعه‌ای از کارت‌ها درست بماند.
     */
    public enum Tier { FEATURED, CARD, ROW }

    /** گروه‌های سایدبار به ترتیب نمایش. */
    public static List<Group> groups() {
        return GROUPS;
    }

    /** لینک‌هایی که حداقل برای یک نقش کارتِ «دسترسی سریع» دارند، به ترتیب کاتالوگ. */
    public static List<Link> shortcuts() {
        List<Link> result = new ArrayList<>();
        for (Group group : GROUPS) {
            for (Link link : group.links()) {
                if (!link.shortcutRoles().isEmpty()) {
                    result.add(link);
                }
            }
        }
        return List.copyOf(result);
    }

    /** Display order only. Visibility continues to use each link's role and permissions. */
    private static final List<String> DASHBOARD_ORDER = List.of("/grades", "/attendance", "/exams", "/homework", "/question-sheets",
                "/curriculum", "/timetable", "/study-plans", "/manage-surveys", "/finance", "/expenses",
                "/approval-queue", "/people", "/calendar", "/school-portal");
    public static List<Link> orderedShortcuts() {
        return shortcuts().stream().sorted(java.util.Comparator.comparingInt(link -> {
            int index = DASHBOARD_ORDER.indexOf(link.href());
            return index < 0 ? DASHBOARD_ORDER.size() : index;
        })).toList();
    }

    /** کارت‌های تمام‌عرض و نیم‌عرضِ پیشخوان: اول FEATURED، بعد CARD، هرکدام به ترتیبِ کاتالوگ. */
    public static List<Link> dailyShortcuts() {
        List<Link> result = new ArrayList<>();
        shortcuts().stream().filter(Link::isFeatured).forEach(result::add);
        shortcuts().stream().filter(Link::isCard).forEach(result::add);
        return List.copyOf(result);
    }

    /**
     * شرطِ Alpine برای نمایش کلِ بخشِ «دسترسی سریع»: نقشِ انتخاب‌شده حداقل
     * یک کارت داشته باشد (برای کاربر بدون عضویت، که نقشی ندارد، پنهان می‌ماند).
     */
    public static String anyShortcutVisibleWhen(String roleExpression) {
        Set<String> roles = new LinkedHashSet<>();
        shortcuts().forEach(link -> roles.addAll(link.shortcutRoles()));
        return includes(roles, roleExpression);
    }

    /**
     * همان، به‌علاوه‌ی «نقشِ سفارشی‌ای که همه‌ی Permissionهای یکی از کارت‌ها را دارد».
     */
    public static String anyShortcutVisibleWhen(String roleExpression, String permissionsExpression) {
        Set<String> roles = new LinkedHashSet<>();
        Set<List<String>> permissionSets = new LinkedHashSet<>();
        shortcuts().forEach(link -> {
            roles.addAll(link.shortcutRoles());
            if (link.visibility() == Visibility.ROLE_OR_PERMISSION) permissionSets.addAll(link.permissionSets());
        });
        return anyOf(includes(roles, roleExpression), permissionSets, customRolePermissions(roleExpression,
                permissionsExpression));
    }

    // نقشِ سفارشی = نقشی که در SYSTEM_ROLES نیست: نقش‌های سیستمی کارت‌هایشان را فقط از shortcutRoles می‌گیرند
    // نقش‌های سیستمی از فهرست صریح نقش‌های هر کارت استفاده می‌کنند.
    private static String customRolePermissions(String roleExpression, String permissionsExpression) {
        return "(!" + includes(SYSTEM_ROLES, roleExpression) + " ? " + permissionsExpression + " : [])";
    }

    private static String includes(java.util.Collection<String> roles, String roleExpression) {
        StringBuilder expression = new StringBuilder("[");
        boolean first = true;
        for (String role : roles) {
            if (!first) {
                expression.append(", ");
            }
            expression.append('\'').append(role).append('\'');
            first = false;
        }
        return expression.append("].includes(").append(roleExpression).append(')').toString();
    }

    /**
     * @param id    کلیدِ پایدار برای state آکاردئون و idهای aria (نه برچسب فارسی)
     * @param label عنوان نمایشی گروه
     */
    public record Group(String id, String label, List<Link> links) {

        /** اجتماعِ نقش‌های لینک‌ها: گروه فقط وقتی دیده می‌شود که یکی از لینک‌هایش دیده شود. */
        public String visibleWhen(String roleExpression) {
            if (links.stream().anyMatch(link -> link.visibility() == Visibility.ALL_SCHOOL_ROLES)) {
                return selectedSchoolRole(roleExpression);
            }
            Set<String> roles = new LinkedHashSet<>();
            links.forEach(link -> roles.addAll(link.roles()));
            return includes(roles, roleExpression);
        }

        /** لینک‌های این گروه که ردیفِ فهرستِ پیشخوان‌اند (دارای shortcutRoles و جایگاهِ ROW). */
        public List<Link> rowShortcuts() {
            return links.stream()
                    .filter(link -> !link.shortcutRoles().isEmpty() && link.tier() == Tier.ROW)
                    .toList();
        }

        /** عنوانِ گروه فقط وقتی دیده می‌شود که یکی از ردیف‌هایش برای نقشِ انتخاب‌شده دیده شود. */
        public String rowsVisibleWhen(String roleExpression, String permissionsExpression) {
            Set<String> roles = new LinkedHashSet<>();
            Set<List<String>> permissionSets = new LinkedHashSet<>();
            rowShortcuts().forEach(link -> {
                roles.addAll(link.shortcutRoles());
                if (link.visibility() == Visibility.ROLE_OR_PERMISSION) permissionSets.addAll(link.permissionSets());
            });
            return anyOf(includes(roles, roleExpression), permissionSets,
                    customRolePermissions(roleExpression, permissionsExpression));
        }

        /** همان، به‌علاوه‌ی «همه‌ی Permissionهای یکی از لینک‌ها» (نقشِ سفارشی). */
        public String visibleWhen(String roleExpression, String permissionsExpression) {
            Set<List<String>> permissionSets = new LinkedHashSet<>();
            links.stream().filter(link -> link.visibility() == Visibility.ROLE_OR_PERMISSION)
                    .forEach(link -> permissionSets.addAll(link.permissionSets()));
            return anyOf(visibleWhen(roleExpression), permissionSets, permissionsExpression);
        }
    }

    public enum Visibility { ROLE_OR_PERMISSION, ALL_SCHOOL_ROLES, LISTED_ROLES }

    /**
     * @param roles         نقش‌هایی که لینک را در سایدبار می‌بینند (فقط نمایش)
     * @param shortcutRoles زیرمجموعه‌ی {@code roles} که برایشان کارت «دسترسی سریع» هم هست
     * @param permissions   <b>همه‌ی</b> این Permissionها را که نقشِ انتخاب‌شده داشته باشد لینک را برایش
     *                      نمایش می‌دهد - برای نقش‌های سفارشی (مثلاً معاونِ دارای TIMETABLE_MANAGE) که در
     *                      {@code roles} نیستند. مجموعه = Permissionِ مدیریتیِ صفحه + Permissionی که
     *                      بارگذاریِ اولیه‌ی <i>مسدودکننده</i>ی صفحه لازم دارد (Permissionها مستقل انتخاب
     *                      می‌شوند: FINANCE_MANAGE بدون FINANCE_VIEW صفحه‌ای می‌دهد که با اولین 403 بسته
     *                      می‌شود، و STUDENT_ENROLL بدون STUDENT_VIEW هم). نه Permissionی که نقش‌های
     *                      خودسرویس هم دارند، مگر در ترکیبی که فقط نقش‌های همان لینک دارند (GRADES_VIEW،
     *                      FINANCE_VIEW تنها). برای نقش‌های سیستمی باید با {@code roles} هم‌خوان باشد
     *                      (NavPermissionsFlowIntegrationTest). خالی = فقط بر اساس نقش (صفحه‌های «من»).
     *                      کارتِ «دسترسی سریع» همچنان فقط بر اساس نقش است.
     * @param alternativePermissions مجموعه‌های جایگزین: صفحه‌ای که «یکی از چند مجوز» می‌پذیرد (ثبت حضور و
     *                      غیاب: معلم ATTENDANCE_RECORD یا مدیر ATTENDANCE_RECORD_ANY) به‌ازای هر جایگزین یک
     *                      مجموعه‌ی «همه» دارد؛ لینک وقتی دیده می‌شود که همه‌ی {@code permissions} <b>یا</b> همه‌ی
     *                      یکی از جایگزین‌ها را نقش داشته باشد. معمولاً خالی است.
     */
    public record Link(String href, String label, String description,
                       List<String> roles, List<String> shortcutRoles, List<String> permissions,
                       List<List<String>> alternativePermissions, String icon, Tier tier, Visibility visibility) {

        public Link(String href, String label, String description, List<String> roles, List<String> shortcutRoles) {
            this(href, label, description, roles, shortcutRoles, List.of());
        }

        public Link(String href, String label, String description,
                    List<String> roles, List<String> shortcutRoles, List<String> permissions) {
            this(href, label, description, roles, shortcutRoles, permissions, List.of(), "", Tier.ROW,
                    Visibility.ROLE_OR_PERMISSION);
        }

        Link withVisibility(Visibility newVisibility) {
            return new Link(href, label, description, roles, shortcutRoles, permissions, alternativePermissions,
                    icon, tier, newVisibility);
        }

        Link withPermissions(String... codes) {
            return new Link(href, label, description, roles, shortcutRoles, List.of(codes), alternativePermissions,
                    icon, tier, visibility);
        }

        /** نامِ آیکن در {@code layout/icon.jte} (DESIGN.md §5b). */
        Link withIcon(String name) {
            return new Link(href, label, description, roles, shortcutRoles, permissions, alternativePermissions,
                    name, tier, visibility);
        }

        /** جایگاهِ کارت در پیشخوان (DESIGN.md §5a)؛ پیش‌فرض {@link Tier#ROW}. */
        Link as(Tier newTier) {
            return new Link(href, label, description, roles, shortcutRoles, permissions, alternativePermissions,
                    icon, newTier, visibility);
        }

        public boolean isFeatured() {
            return tier == Tier.FEATURED;
        }

        public boolean isCard() {
            return tier == Tier.CARD;
        }

        /** یک مجموعه‌ی جایگزین (همه‌ی این مجوزها) کنارِ {@code permissions}؛ «یا» بین مجموعه‌ها. */
        Link orPermissions(String... codes) {
            List<List<String>> alternatives = new ArrayList<>(alternativePermissions);
            alternatives.add(List.of(codes));
            return new Link(href, label, description, roles, shortcutRoles, permissions, List.copyOf(alternatives),
                    icon, tier, visibility);
        }

        /** {@code permissions} و جایگزین‌ها، هرکدام یک مجموعه‌ی «همه»؛ مجموعه‌ی خالی نادیده گرفته می‌شود. */
        public List<List<String>> permissionSets() {
            List<List<String>> sets = new ArrayList<>();
            sets.add(permissions);
            sets.addAll(alternativePermissions);
            return List.copyOf(sets);
        }

        /** نمایش در سایدبار: نقشِ انتخاب‌شده در {@code roles} باشد یا همه‌ی {@code permissions} (یا یک جایگزین) را داشته باشد. */
        public String visibleWhen(String roleExpression, String permissionsExpression) {
            return visibility == Visibility.ROLE_OR_PERMISSION
                    ? anyOf(visibleWhen(roleExpression), permissionSets(), permissionsExpression)
                    : visibleWhen(roleExpression);
        }

        public String visibleWhen(String roleExpression) {
            return visibility == Visibility.ALL_SCHOOL_ROLES
                    ? selectedSchoolRole(roleExpression) : includes(roles, roleExpression);
        }

        public String sidebarLabel() {
            return switch (href) {
                case "/people" -> "اعضا و کاربران";
                case "/approval-queue" -> "صف تأیید و نظارت";
                case "/classes" -> "کلاس‌های درسی";
                case "/students" -> "دانش‌آموزان و اولیا";
                case "/grades" -> "دفتر ثبت نمرات";
                case "/attendance" -> "حضور و غیاب کلاسی";
                case "/disciplinary-records" -> "موارد انضباطی";
                case "/timetable" -> "برنامه هفتگی مدارس";
                case "/curriculum" -> "بانک سؤالات و سرفصل‌ها";
                case "/exams" -> "آزمون‌های آنلاین";
                case "/study-plans" -> "برنامه‌ریزی مطالعاتی";
                case "/manage-surveys" -> "نظرسنجی و ارزیابی";
                case "/finance" -> "شهریه و اقساط";
                case "/expenses" -> "هزینه‌های جاری مدرسه";
                case "/school-portal" -> "پرتال عمومی مدرسه";
                case "/promotion" -> "ارتقای پایه سالانه";
                default -> label;
            };
        }

        public String gridVisibleWhen(String roleExpression, String permissionsExpression) {
            String condition = shortcutVisibleWhen(roleExpression, permissionsExpression);
            // Keep the remaining administrator tools in the sidebar. Students replaces unavailable homework.
            if (!shortcutRoles.contains(ADMIN) || DASHBOARD_ORDER.contains(href) || href.equals("/students")) return condition;
            return roleExpression + " !== 'SCHOOL_ADMIN' && (" + condition + ")";
        }

        public String shortcutVisibleWhen(String roleExpression) {
            return includes(shortcutRoles, roleExpression);
        }

        /**
         * کارت «دسترسی سریع»: نقشِ انتخاب‌شده در {@code shortcutRoles} باشد، یا نقشِ <b>سفارشی</b> باشد و همه‌ی
         * {@code permissions} را داشته باشد (همان قاعده‌ی سایدبار؛ نقش‌های سیستمی همچنان فقط بر اساس نقش).
         */
        public String shortcutVisibleWhen(String roleExpression, String permissionsExpression) {
            if (visibility == Visibility.LISTED_ROLES) return shortcutVisibleWhen(roleExpression);
            return anyOf(includes(shortcutRoles, roleExpression), permissionSets(),
                    customRolePermissions(roleExpression, permissionsExpression));
        }
    }

    private static String selectedSchoolRole(String roleExpression) {
        return "Boolean(" + roleExpression + ") && " + roleExpression + " !== 'PLATFORM_ADMIN'";
    }

    // «شرطِ نقش || داشتنِ همه‌ی Permissionهای یک لینک (برای هر لینک)» به‌صورت عبارتِ Alpine؛ بدون
    // Permission همان شرطِ نقش
    private static String anyOf(String roleCondition, java.util.Collection<List<String>> permissionSets,
                                String permissionsExpression) {
        StringBuilder expression = new StringBuilder(roleCondition);
        for (List<String> codes : permissionSets) {
            if (codes.isEmpty()) {
                continue;
            }
            StringBuilder list = new StringBuilder("[");
            boolean first = true;
            for (String code : codes) {
                if (!first) {
                    list.append(", ");
                }
                list.append('\'').append(code).append('\'');
                first = false;
            }
            list.append(']');
            expression.append(" || ").append(list).append(".every(p => ").append(permissionsExpression)
                    .append(".includes(p))");
        }
        return expression.toString();
    }
}
