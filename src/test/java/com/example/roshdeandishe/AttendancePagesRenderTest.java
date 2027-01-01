package com.example.roshdeandishe;

import com.example.roshdeandishe.web.model.NavbarModel;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.Test;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * قالب‌های حضور و غیاب و تقویم مدرسه (openspec/changes/attendance.md) بدون Spring و Docker: ساختار صفحه،
 * اقدامِ اصلی در هدر، حالت‌های خالی که راه را نشان می‌دهند، ورودی‌های تاریخ، modalها و نبودنِ ویژگیِ فیزیکیِ
 * راست/چپ. رفتارِ Alpine (بارگذاری، رقابتِ پاسخ‌ها، تبدیلِ جلالی) در مرورگر راستی‌آزمایی می‌شود؛ پروژه تست JS ندارد.
 */
class AttendancePagesRenderTest {

    private static final NavbarModel NAVBAR = new NavbarModel("مدیر نمونه",
            List.of(new NavbarModel.SchoolOption(1L, "مدرسه‌ی نمونه", List.of("SCHOOL_ADMIN"))));

    private final TemplateEngine engine = TemplateEngine.createPrecompiled(ContentType.Html);

    private String render(String template) {
        StringOutput output = new StringOutput();
        engine.render(template, Map.of("navbar", NAVBAR), output);
        return output.toString();
    }

    private static String resource(String path) throws IOException {
        try (InputStream in = AttendancePagesRenderTest.class.getResourceAsStream(path)) {
            assertThat(in).as(path).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static int count(String html, String needle) {
        return html.split(java.util.regex.Pattern.quote(needle), -1).length - 1;
    }

    // ------------------------------------------------------------------ /attendance

    @Test
    void theRecordingPageHasClassAndDayPickersAndTheRosterWithPerStudentControls() {
        String html = render("attendance.jte");

        assertThat(html).contains("x-data=\"attendancePage()\"");
        assertThat(html).contains("id=\"attClass\"", "id=\"attDay\"", "id=\"attToday\"", "id=\"attRoster\"");
        assertThat(html).contains("data-attendance-school=\"1\"", "data-today=\"", "data-zone=\"",
                "کلاس انتخاب‌شده در دسترس نیست", ":selected=\"!classId\"");
        // حاضر (پیش‌فرض) / غایب / تأخیر، «موجه» فقط برای غایب، و یادداشتِ اختیاری
        assertThat(html).contains("x-for=\"status in statuses\"", "@click=\"setStatus(item.row, status.code)\"");
        assertThat(html).contains("x-model=\"item.row.excused\"", "موجه").contains("یادداشت (اختیاری)");
        assertThat(html).contains("x-show=\"item.row.status === 'ABSENT'\"", "x-show=\"item.row.status !== 'PRESENT'\"");
        assertThat(html).contains("x-model=\"item.row.note\"", "item.row.studentId", "!saving && hasRollChanges()")
                .doesNotContain("x-data=\"{ row: item.row");
        // روز جلالیِ تایپ‌شده؛ ISO فقط در state/سیم (date-input.js) است، نه در فرم
        assertThat(html).contains("x-model=\"dayText\"", "dir=\"ltr\"");
    }

    @Test
    void thePrimaryActionIsTheOnlyLinkButtonAndSitsInAStickyBarAfterTheRoster() {
        String html = render("attendance.jte");

        assertThat(html).contains("id=\"attendanceSave\"").contains("x-text=\"saveLabel()\">ثبت حضور و غیاب</span>");
        assertThat(html).contains("@click=\"save\"").contains(":class=\"{ 'is-loading': saving }\"");
        assertThat(count(html, "button is-link")).isEqualTo(1);
        // نوار چسبیده بعد از فهرست می‌آید و فقط وقتی فهرست و روزِ قابل‌ثبت هست دیده می‌شود
        assertThat(html).contains("id=\"attBar\"").contains("app-att-bar");
        assertThat(html.indexOf("id=\"attRoster\"")).isLessThan(html.indexOf("id=\"attBar\""));
        assertThat(html.indexOf("id=\"attBar\"")).isLessThan(html.indexOf("id=\"attendanceSave\""));
        assertThat(html).contains("rows.length > 0 && rollRecordable()");
        // سرصفحه دیگر دکمه ندارد (سرریزِ موبایل از همان level بود)
        assertThat(html).doesNotContain("level-right").doesNotContain("level is-mobile");
    }

    @Test
    void aLongRollHasANameSearchAndTheBarShowsLiveCounts() {
        String html = render("attendance.jte");

        assertThat(html).contains("id=\"attSearch\"", "x-model=\"query\"", "rows.length > 8");
        assertThat(html).contains("x-for=\"item in visibleRows()\"");
        assertThat(html).contains("id=\"attNoMatch\"", "دانش‌آموزی با این نام پیدا نشد");
        assertThat(html).contains("id=\"attBarSummary\"", "countOf('ABSENT')", "countOf('LATE')");
        assertThat(html).contains("/js/digits.js", "/js/list-search.js");
        assertThat(html.indexOf("/js/list-search.js")).isLessThan(html.indexOf("/js/attendance.js"));
    }

    @Test
    void theRollStateIsAlwaysClear() {
        String html = render("attendance.jte");

        // گرفته شده / هنوز نه / روزِ غیردرسی / روزِ آینده
        assertThat(html).contains("id=\"attTaken\"", "id=\"attNotTaken\"", "id=\"attNotSchoolDay\"", "id=\"attFutureDay\"");
        assertThat(html).contains("حضور و غیاب این کلاس در این روز ثبت شده است");
        assertThat(html).contains("دانش‌آموزانی که غیبت یا تأخیرشان را مشخص نکنید، حاضر ثبت می‌شوند");
        assertThat(html).contains("این روز طبق تقویم مدرسه تعطیل است.");
    }

    @Test
    void emptyStatesTeachWhatToDoNext() {
        String html = render("attendance.jte");

        assertThat(html).contains("کلاسی برای ثبت پیدا نشد").contains("href=\"/classes\"");
        assertThat(html).contains("در این کلاس هنوز دانش‌آموزی ثبت‌نام نشده است").contains("href=\"/students\"");
        assertThat(html).contains("در حال بارگذاری");
    }

    @Test
    void controlsAreNeverHiddenByPermissionAndErrorsGoToTheSharedNoticeArea() {
        String html = render("attendance.jte");

        // ناحیه‌ی خطا و پیامِ موفقیتِ مشترک (school-scope)
        assertThat(html).contains("x-show=\"error\"", "x-show=\"notice\"");
        // هیچ کنترلی به نقش/Permission وابسته نیست (design-page Step 3): ناوبار فقط پیش از بدنه‌ی صفحه می‌آید
        String body = html.substring(html.indexOf("id=\"main-content\""));
        assertThat(body).doesNotContain("$store.nav").doesNotContain("selectedRole").doesNotContain("permissions.includes");
        assertThat(html).containsPattern("<template x-if=\"schoolId\">");
    }

    @Test
    void theRecordingPageLoadsItsScriptsInOrderAndItsStyles() {
        String html = render("attendance.jte");

        assertThat(html).contains("/js/date-input.js", "/js/school-api.js", "/js/attendance.js", "/css/attendance.css");
        assertThat(html.indexOf("/js/calendar.js")).isLessThan(html.indexOf("/js/date-input.js"));
        assertThat(html.indexOf("/js/school-api.js")).isLessThan(html.indexOf("/js/attendance.js"));
    }

    // ------------------------------------------------------------------ /attendance/report

    @Test
    void theReportPageHasThreeTabsAndTheQueryButtonAsItsPrimaryAction() {
        String html = render("attendance-report.jte");

        assertThat(html).contains("x-data=\"attendanceReportPage()\"");
        assertThat(html).contains("id=\"attTabDay\"", "id=\"attTabRange\"", "id=\"attTabExcuses\"",
                "id=\"attPanelDay\"", "id=\"attPanelRange\"", "id=\"attPanelExcuses\"");
        assertThat(html).contains("غایبان روز", "گزارش بازه‌ای", "درخواست‌های موجه‌کردن غیبت");
        assertThat(html).contains("id=\"attendanceRun\"").contains("نمایش گزارش</button>");
        assertThat(count(html, "button is-link")).isEqualTo(1);
        assertThat(html.indexOf("id=\"attendanceRun\"")).isLessThan(html.indexOf("id=\"attTabDay\""));
        // تأیید/ردِ عذر می‌نویسد: ناحیه‌ی پیامِ موفقیتِ مشترک (کامپوننت `notice` دارد)
        assertThat(html).contains("x-show=\"notice\"");
    }

    @Test
    void theExcusesTabHasAStatusFilterOptionalDatesAndTheDecisionTable() {
        String html = render("attendance-report.jte");

        assertThat(html).contains("id=\"attExcStatus\"", "x-model=\"excStatus\"", "value=\"PENDING\"", "value=\"APPROVED\"",
                "value=\"REJECTED\"", "در انتظار", "تأییدشده", "ردشده");
        assertThat(html).contains("id=\"attExcFrom\"", "id=\"attExcTo\"", "x-model=\"excFromText\"", "x-model=\"excToText\"");
        assertThat(html).contains("id=\"attExcTable\"");
        assertThat(html).contains(">دانش‌آموز</th>", ">تاریخ غیبت</th>", ">دلیل غیبت</th>", ">وضعیت</th>");
        // «تأیید» و «رد» مستقیم و بدونِ modal، هر دو روی ردیفِ در انتظار، با is-loading؛ هیچ modalی در صفحه نیست
        assertThat(html).contains("@click=\"decide(row, 'APPROVED')\">تأیید</button>", "@click=\"decide(row, 'REJECTED')\">رد</button>");
        assertThat(html).contains("x-if=\"row.status === 'PENDING'\"", "'is-loading': isDeciding(row, 'APPROVED')");
        assertThat(html).doesNotContain("class=\"modal\"");
        // هنوز تنها یک دکمه‌ی اصلی (نمایش گزارش)
        assertThat(count(html, "button is-link")).isEqualTo(1);
        // حالت خالیِ هر وضعیت از state می‌آید و صفحه‌بندیِ ۲۵ ردیفی دارد
        assertThat(html).contains("id=\"attExcEmpty\"");
        assertThat(HtmlUtils.htmlUnescape(html)).contains("excusesLoaded && !excusesLoading && excuses.length === 0");
        assertThat(html).contains("id=\"attExcPagination\"", "x-show=\"excPaginated()\"");
    }

    @Test
    void theExcusesTabScriptSendsTheDecisionAndShowsTheSuccessWording() throws IOException {
        String script = resource("/static/js/attendance-report.js");

        assertThat(script).contains("/excuses/${row.id}/decision", "{ decision }", "'درخواست تأیید شد و غیبت موجه ثبت شد.'", "'درخواست موجه‌کردن غیبت رد شد.'",
                "درخواستی در انتظار بررسی نیست.");
        assertThat(script).contains("status=${encodeURIComponent(status)}");
    }

    @Test
    void theDayTabShowsTheAdminFigureAndAClassCardWithTotals() {
        String html = render("attendance-report.jte");

        assertThat(html).contains("id=\"attSummaryBox\"", "id=\"attSummaryFigure\"", "id=\"attSummaryEmpty\"", "id=\"attSummaryClosed\"");
        assertThat(html).contains("class=\"progress is-primary\"").contains("درصد حضور");
        assertThat(html).contains("هنوز حضور و غیابی ثبت نشده است");
        assertThat(html).contains("id=\"attClassesWithoutRoll\"").contains("کلاس بدون حضور و غیاب");
        // کارتِ کلاس: ثبت شد / ثبت نشده، جمع‌ها، موجه
        assertThat(html).contains("id=\"attCards\"", "app-att-class", "ثبت شد", "ثبت نشده", "همه حاضر بودند.");
        assertThat(html).contains("غایب:", "موجه:", "تأخیر:");
        // روزِ غیردرسی پیامِ خودش را دارد و به تقویمِ مدرسه می‌برد
        assertThat(html).contains("تعطیل است و گزارشی ندارد").contains("href=\"/calendar\"");
    }

    @Test
    void theRangeTabHasStartEndClassAndNameFiltersAndTheFiveColumnTable() {
        String html = render("attendance-report.jte");

        assertThat(html).contains("id=\"attFrom\"", "id=\"attTo\"", "id=\"attClassFilter\"", "id=\"attName\"");
        assertThat(html).contains("x-model=\"fromText\"", "x-model=\"toText\"");
        assertThat(html).contains("همهٔ کلاس‌ها", "نام دانش‌آموز");
        assertThat(html).contains("id=\"attRangeTable\"");
        assertThat(html).contains(">دانش‌آموز</th>", ">کلاس</th>", ">روزهای غیبت</th>", ">روزهای تأخیر</th>", ">روزهای حضور</th>");
        // صفحه‌بندیِ سمت‌مرورگر برای بیش از ۲۵ ردیف
        assertThat(html).contains("id=\"attPagination\"", "x-show=\"paginated()\"");
    }

    @Test
    void anEmptyRangeSaysSoAndTeachesWhatToChange() {
        String html = render("attendance-report.jte");

        assertThat(html).contains("در این بازه حضور و غیابی ثبت نشده است");
        assertThat(html).contains("بازهٔ دیگری انتخاب کنید").contains("href=\"/attendance\"");
        assertThat(HtmlUtils.htmlUnescape(html)).contains("rangeLoaded && !rangeLoading && rows.length === 0");
    }

    @Test
    void theRangeRowsShowThePercentWithABarAndLinkToTheStudentSheet() {
        String html = render("attendance-report.jte");

        assertThat(html).contains(">درصد حضور</th>", "x-text=\"pct(row.presentPercent)\"");
        assertThat(html).contains(":aria-label=\"'درصد حضور ' + row.studentName\"", ":value=\"bar(row.presentPercent)\"");
        // برگه‌ی چاپی در برگه‌ی تازه، با بازه‌ی ISO از state
        assertThat(html).contains(":href=\"sheetHref(row)\"", "target=\"_blank\"", "rel=\"noopener\"", "برگهٔ حضور و غیاب");
        assertThat(html).contains("class=\"table-container\"");
    }

    @Test
    void theClassesTabListsClassesWithABarAndLinksBackToTheirStudents() {
        String html = render("attendance-report.jte");

        assertThat(html).contains("id=\"attTabClasses\"", "id=\"attPanelClasses\"", "id=\"attClassList\"");
        assertThat(html).contains("x-for=\"item in classRows\"", "x-text=\"pct(item.presentPercent)\"");
        assertThat(html).contains("فقط کلاس‌هایی در فهرست‌اند که در این بازه برایشان حضور و غیاب ثبت شده است.");
        assertThat(html).contains("@click.prevent=\"showClassStudents(item)\">دانش‌آموزان</a>");
        assertThat(HtmlUtils.htmlUnescape(html)).contains("classReportLoaded && !classReportLoading && classRows.length === 0");
        assertThat(html).contains("در این بازه حضور و غیابی ثبت نشده است");
        // بازه‌ی مشترک: ورودی‌ها بیرون از پنلِ بازه‌ای و برای هر سه بخش دیده می‌شوند
        assertThat(html.indexOf("id=\"attFrom\"")).isLessThan(html.indexOf("id=\"attPanelRange\""));
        assertThat(html).contains("x-show=\"rangeTab()\"");
    }

    @Test
    void theTeachersTabExplainsTheOverlapAndExpandsToTheClasses() {
        String html = render("attendance-report.jte");

        assertThat(html).contains("id=\"attTabTeachers\"", "id=\"attPanelTeachers\"", "id=\"attTeacherNote\"");
        assertThat(html).contains("کلاس مشترک در گزارش هر معلم تکرار می‌شود. بنابراین مجموع ردیف‌ها ممکن است از آمار مدرسه بیشتر باشد.");
        assertThat(html).contains("x-for=\"item in teacherRows\"", "x-text=\"teacherLabel(item)\"", "x-for=\"cls in item.classes\"");
        assertThat(html).contains(":aria-expanded=\"isExpanded(item) ? 'true' : 'false'\"", "@click=\"toggleTeacher(item)\">کلاس‌ها</button>");
        assertThat(HtmlUtils.htmlUnescape(html)).contains("teacherLoaded && !teacherLoading && teacherRows.length === 0");
        // هنوز تنها یک دکمه‌ی اصلی
        assertThat(count(html, "button is-link")).isEqualTo(1);
    }

    @Test
    void theReportPageLoadsItsScriptsAndStyles() {
        // (بخشِ درخواست‌های موجه‌کردن غیبت هم از همین فایل‌ها می‌خواند و فایلِ تازه‌ای نمی‌خواهد)
        String html = render("attendance-report.jte");

        assertThat(html).contains("/js/date-input.js", "/js/school-api.js", "/js/attendance-report-logic.js",
                "/js/attendance-report.js", "/css/attendance.css");
        assertThat(html.indexOf("/js/school-api.js")).isLessThan(html.indexOf("/js/attendance-report.js"));
        assertThat(html.indexOf("/js/attendance-report-logic.js")).isLessThan(html.indexOf("/js/attendance-report.js"));
    }

    // ------------------------------------------------------------------ /calendar

    @Test
    void theCalendarPageListsClosedDaysByMonthWithTheAddActionInTheHeader() {
        String html = render("calendar.jte");

        assertThat(html).contains("x-data=\"schoolCalendarPage()\"");
        assertThat(html).contains("id=\"calendarAdd\"").contains("افزودن روز تعطیل</button>");
        assertThat(count(html, "button is-link")).isEqualTo(2); // سرصفحه + «افزودن» داخل modal (یک modal در هر لحظه)
        assertThat(html.indexOf("id=\"calendarAdd\"")).isLessThan(html.indexOf("id=\"calendarMonth\""));
        assertThat(html).contains("id=\"calendarPrev\"", "id=\"calendarNext\"", "id=\"calendarMonth\"", "id=\"calendarYear\"");
        assertThat(html).contains("id=\"calendarTable\"", "id=\"calendarMonthTitle\"");
    }

    @Test
    void theCalendarEmptyStateTeachesAndTheDateInputIsATypedJalaliField() {
        String html = render("calendar.jte");

        assertThat(html).contains("برای این ماه تعطیلی‌ای ثبت نشده است").contains("«افزودن روز تعطیل» را بزنید");
        assertThat(html).contains("id=\"calendarDate\"", "x-model=\"add.date\"", "dir=\"ltr\"");
        assertThat(html).contains("رقم‌های فارسی هم پذیرفته می‌شوند");
        assertThat(html).contains("id=\"calendarTitleInput\"", "maxlength=\"128\"");
        // اعتبارسنجی: کنارِ فیلد و خلاصه در modal
        assertThat(html).contains("x-show=\"add.dateError\"", "x-show=\"add.titleError\"", "x-show=\"add.error\"");
    }

    @Test
    void removingNeedsAConfirmModalAndOnlyOneModalIsOpenAtATime() {
        String html = render("calendar.jte");

        assertThat(html).contains("x-ref=\"addModal\"", "x-ref=\"confirmModal\"");
        assertThat(html).contains("aria-labelledby=\"calendarAddTitle\"", "aria-labelledby=\"calendarConfirmTitle\"");
        assertThat(html).contains("id=\"calendarConfirmDelete\"").contains("حذف قطعی");
        assertThat(html).contains("window.ModalFocus.trap($event, $el)");
        assertThat(html).contains("/js/modal-focus.js", "/js/school-calendar.js", "/js/date-input.js");
    }

    // ------------------------------------------------------------------ RTL

    @Test
    void noPageOrStyleUsesPhysicalLeftRight() throws IOException {
        for (String template : List.of("attendance.jte", "attendance-report.jte", "calendar.jte", "my-attendance.jte")) {
            assertThat(render(template)).as(template)
                    .doesNotContainPattern("(?i)(margin|padding|border)-(left|right)")
                    .doesNotContainPattern("(?i)text-align:\\s*(left|right)")
                    .doesNotContain("is-pulled-left").doesNotContain("is-pulled-right");
        }
        assertThat(resource("/static/css/attendance.css")).doesNotContainPattern("(?i)\\b(left|right)\\b");
        for (String script : List.of("date-input", "school-api", "school-calendar", "attendance", "attendance-report", "attendance-report-logic")) {
            assertThat(resource("/static/js/" + script + ".js")).as(script)
                    .doesNotContainPattern("(?i)\\b(margin|padding|border|text-align)-?(left|right)\\b");
        }
    }

    @Test
    void theScriptsNeverUseBrowserDialogs() throws IOException {
        for (String script : List.of("school-calendar", "attendance", "attendance-report", "school-api")) {
            assertThat(resource("/static/js/" + script + ".js")).as(script)
                    .doesNotContainPattern("\\balert\\(")
                    .doesNotContainPattern("window\\.confirm\\(")
                    .doesNotContainPattern("(?<![.\\w])confirm\\(");
        }
    }
}
