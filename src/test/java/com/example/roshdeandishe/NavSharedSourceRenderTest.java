package com.example.roshdeandishe;

import com.example.roshdeandishe.web.model.DashboardModel;
import com.example.roshdeandishe.web.model.MembershipRow;
import com.example.roshdeandishe.web.model.SchoolEntryRow;
import com.example.roshdeandishe.web.model.NavCatalog;
import com.example.roshdeandishe.web.model.NavbarModel;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.Test;
import org.springframework.web.util.HtmlUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * سایدبار و «دسترسی سریع» پیشخوان را مستقیم (بدون Spring/Docker) رندر می‌کند
 * تا دو چیز قفل شود: هر دو از NavCatalog می‌آیند (لینکِ کارت‌ها همه در
 * سایدبار هم هست) و ترتیبِ محتوای پیشخوان (دسترسی سریع ← عضویت‌ها ← نشانی
 * ورود مدرسه ← شماره تلفن).
 */
class NavSharedSourceRenderTest {

    private static final NavbarModel NAVBAR = new NavbarModel("سارا احمدی",
            List.of(new NavbarModel.SchoolOption(1L, "مدرسه‌ی نمونه", List.of("SCHOOL_ADMIN", "TEACHER"))));

    // «/» هم مجاز است: /attendance/report یک مسیر دوبخشی است
    private static final Pattern HREF = Pattern.compile("href=\"(/[a-z/-]+)\"");

    private final TemplateEngine engine = TemplateEngine.createPrecompiled(ContentType.Html);

    private String render(String template, Map<String, Object> params) {
        StringOutput output = new StringOutput();
        engine.render(template, params, output);
        return output.toString();
    }

    private static DashboardModel dashboardModel() {
        return new DashboardModel("سارا احمدی", "sara@example.com", null,
                List.of(new MembershipRow(1L, "مدرسه‌ی نمونه", "SCHOOL_ADMIN", true)),
                List.of(new SchoolEntryRow(1L, "مدرسه‌ی نمونه", "rosh")), false, List.of());
    }

    private static Set<String> hrefsIn(String html) {
        Set<String> hrefs = new LinkedHashSet<>();
        Matcher matcher = HREF.matcher(html);
        while (matcher.find()) {
            hrefs.add(matcher.group(1));
        }
        return hrefs;
    }

    @Test
    void bothDrawerTriggersShareFocusHandlingAndLoadTheHelperOnce() {
        for (String html : List.of(render("people.jte", Map.of("navbar", NAVBAR)),
                render("dashboard.jte", Map.of("model", dashboardModel(), "navbar", NAVBAR)))) {
            assertThat(html).containsOnlyOnce("src=\"/js/modal-focus.js\"")
                    .contains("if (menuOpen) window.ModalFocus.trap($event, $el)",
                            "@approval-count.window=\"setPending($event.detail)\"");
            assertThat(html.split("toggleMenu", -1)).hasSize(3);
        }
    }

    @Test
    void accountMenuHasANameEvenWhenTheMobileLayoutHidesTheUserLabel() {
        String html = render("layout/navbar.jte", Map.of("navbar", NAVBAR));
        assertThat(html).containsPattern("<button[^>]*aria-controls=\"app-account-menu\"[^>]*aria-label=\"منوی حساب کاربری سارا احمدی\"");
    }

    @Test
    void peopleUsesDistinctUserCountAndSeparateFilterAndInvitationOptions() {
        String html = render("people.jte", Map.of("navbar", NAVBAR));
        assertThat(html).contains("memberCount.toLocaleString", "code in filterRoleCodes", "code in roleCodes",
                "member.hasPassword ?", "عضویت غیرفعال", "در انتظار فعال‌سازی",
                "role=\"switch\"", ":aria-checked=\"member.active\"", "aria-labelledby=\"invite-title\"")
                .containsSubsequence("نام و نام خانوادگی</th>", "نقش سازمانی</th>", "اطلاعات تماس</th>",
                        "وضعیت حساب</th>", "فعال‌سازی عضویت</th>", "عملیات</th>");
    }

    @Test
    void sidebarRendersEveryCatalogLinkAndGroup() {
        String html = render("layout/navbar.jte", Map.of("navbar", NAVBAR));

        NavCatalog.groups().forEach(group -> {
            assertThat(html).contains("data-group=\"" + group.id() + "\"");
            group.links().forEach(link -> assertThat(html).contains("href=\"" + link.href() + "\""));
        });
    }

    @Test
    void sidebarLinkVisibilityComesFromTheCatalogRoles() {
        String html = render("layout/navbar.jte", Map.of("navbar", NAVBAR));

        // `'` و `&&` ممکن است escape شوند؛ مرورگر قبل از Alpine دوباره decode می‌کند
        String decoded = HtmlUtils.htmlUnescape(html);
        assertThat(decoded).contains(
                "href=\"/people\" x-show=\"['SCHOOL_ADMIN'].includes(selectedRole) "
                        + "|| ['MEMBERSHIP_MANAGE'].every(p => permissions.includes(p))\"",
                "href=\"/students\" x-show=\"['SCHOOL_ADMIN', 'TEACHER'].includes(selectedRole) "
                        + "|| ['STUDENT_ENROLL', 'STUDENT_VIEW'].every(p => permissions.includes(p))\"",
                // صفحه‌های «من» فقط بر اساس نقش‌اند (Permissionِ خودسرویس مثل GRADES_VIEW معیار نیست)
                "href=\"/my-grades\" x-show=\"['STUDENT', 'PARENT'].includes(selectedRole)\"",
                "href=\"/my-attendance\" x-show=\"['STUDENT', 'PARENT'].includes(selectedRole)\"");
    }

    @Test
    void theNavbarCarriesTheSelectedRolesPermissionsForCustomRoles() {
        NavbarModel navbar = new NavbarModel("معاون", List.of(new NavbarModel.SchoolOption(
                7L, "مدرسه‌ی نمونه", List.of("DEPUTY"),
                Map.of("DEPUTY", List.of("TIMETABLE_MANAGE", "CLASS_VIEW")))));

        String html = HtmlUtils.htmlUnescape(render("layout/navbar.jte", Map.of("navbar", navbar)));

        // schoolNavbar(roles، Permissionهای هر نقش) و لینکی که با Permission نشان داده می‌شود
        assertThat(html).contains("schoolNavbar({7: ['DEPUTY',],}, {7: {'DEPUTY': ['TIMETABLE_MANAGE','CLASS_VIEW',],},})");
        assertThat(html).contains("href=\"/timetable\" x-show=\"['SCHOOL_ADMIN'].includes(selectedRole) "
                + "|| ['TIMETABLE_MANAGE'].every(p => permissions.includes(p))\"");
    }

    @Test
    void theNavbarCarriesEachSchoolsWeekStartForTheCalendar() {
        NavbarModel navbar = new NavbarModel("سارا", List.of(
                new NavbarModel.SchoolOption(5L, "ایرانی", List.of("TEACHER")),
                new NavbarModel.SchoolOption(9L, "اروپایی", List.of("TEACHER"), Map.of(),
                        com.example.roshdeandishe.school.SchoolFacade.WeekStart.MONDAY)));

        assertThat(navbar.weekStartsJson()).isEqualTo("{\"5\":\"SAT\",\"9\":\"MON\"}");

        String html = HtmlUtils.htmlUnescape(render("layout/navbar.jte", Map.of("navbar", navbar)));
        assertThat(html).contains("data-week-starts=\"{\"5\":\"SAT\",\"9\":\"MON\"}\"");
    }

    @Test
    void aNavbarWithoutSchoolsHasAnEmptyWeekStartMap() {
        assertThat(new NavbarModel("بی‌مدرسه", List.of()).weekStartsJson()).isEqualTo("{}");
    }

    @Test
    void permissionsAreEmptyForSystemRolesRenderedWithoutThem() {
        String html = HtmlUtils.htmlUnescape(render("layout/navbar.jte", Map.of("navbar", NAVBAR)));

        assertThat(html).contains("schoolNavbar({1: ['SCHOOL_ADMIN','TEACHER',],}, {1: {'SCHOOL_ADMIN': [],'TEACHER': [],},})");
    }

    @Test
    void everyDashboardShortcutLinkAlsoExistsInTheSidebar() {
        Map<String, Object> params = Map.of("model", dashboardModel(), "navbar", NAVBAR);
        String dashboard = render("dashboard.jte", params);
        String sidebar = render("layout/navbar.jte", Map.of("navbar", NAVBAR));

        List<String> shortcutHrefs = new ArrayList<>();
        // کارت‌ها و ردیف‌های فهرست همه data-shortcut دارند (DESIGN.md §5a)
        Matcher card = Pattern.compile("<a class=\"[^\"]*\" href=\"(/[a-z/-]+)\" data-shortcut").matcher(dashboard);
        while (card.find()) {
            shortcutHrefs.add(card.group(1));
        }

        assertThat(shortcutHrefs).isNotEmpty()
                .containsExactlyInAnyOrderElementsOf(NavCatalog.shortcuts().stream().map(l -> l.href()).toList());
        assertThat(hrefsIn(sidebar)).containsAll(shortcutHrefs);
    }

    @Test
    void shortcutCardsAreGatedByTheSelectedRoleStore() {
        String html = HtmlUtils.htmlUnescape(render("dashboard.jte",
                Map.of("model", dashboardModel(), "navbar", NAVBAR)));

        // Alpine فقط زیر یک x-data ریشه x-show را اجرا می‌کند؛ بدونش کارت‌ها برای
        // همیشه با x-cloak پنهان می‌مانند (کامپایل و رندر JTE این را نشان نمی‌دهد)
        assertThat(html).containsPattern("<section[^>]*dashboard-shortcuts-title[^>]* x-data[ >\\n]");
        // کارتِ مدیریتی: نقش‌های کارت || (فقط نقشِ سفارشی) همه‌ی Permissionهای لینک
        assertThat(html).contains("x-show=\"['SCHOOL_ADMIN', 'TEACHER'].includes($store.nav.selectedRole) || "
                + "['STUDENT_ENROLL', 'STUDENT_VIEW'].every(p => (!['SCHOOL_ADMIN', 'TEACHER', 'STUDENT', 'PARENT', "
                + "'FINANCE_ADMIN'].includes($store.nav.selectedRole) ? $store.nav.permissions : []).includes(p))\"");
        // کارتِ «من»: فقط بر اساس نقش
        assertThat(html).contains("x-show=\"['STUDENT'].includes($store.nav.selectedRole)\"");
    }

    @Test
    void roleSwitcherShowsTheCustomRoleDisplayNameNotItsCode() {
        NavbarModel navbar = new NavbarModel("معاون", List.of(new NavbarModel.SchoolOption(
                7L, "مدرسه‌ی نمونه", List.of("SCHOOL_ADMIN", "DEPUTY"))),
                Map.of(7L, Map.of("DEPUTY", "معاون آموزشی")));

        String html = render("layout/navbar.jte", Map.of("navbar", navbar));

        // دکمه و منوی نقش در نوار بالا، و انتخاب نقش در کشوی موبایل.
        assertThat(html.split("معاون آموزشی", -1).length - 1).isEqualTo(3);
        assertThat(html).contains("aria-controls=\"app-role-menu\"");
        assertThat(html).contains("مدیر مدرسه");
        assertThat(html).doesNotContainPattern(">\\s*DEPUTY\\s*<");
    }

    @Test
    void roleLabelFallsBackToTheSystemLabelThenTheRawCode() {
        NavbarModel navbar = new NavbarModel("x", List.of(), Map.of(7L, Map.of("DEPUTY", "معاون آموزشی")));

        assertThat(navbar.roleLabel(7L, "DEPUTY")).isEqualTo("معاون آموزشی");
        assertThat(navbar.roleLabel(7L, "TEACHER")).isEqualTo("معلم");
        // همنامیِ نقش سفارشی در مدرسه‌ی دیگر نشت نمی‌کند
        assertThat(navbar.roleLabel(8L, "DEPUTY")).isEqualTo("DEPUTY");
    }

    @Test
    void dashboardSectionsAreOrderedShortcutsSchoolEntryMembershipsPhone() {
        String html = render("dashboard.jte", Map.of("model", dashboardModel(), "navbar", NAVBAR));

        int shortcuts = html.indexOf("dashboard-shortcuts-title");
        int memberships = html.indexOf("<table");
        int schoolEntry = html.indexOf("schoolEntryLinks()");
        int phone = html.indexOf("phoneNumberField()");

        assertThat(shortcuts).isPositive();
        assertThat(shortcuts).isLessThan(schoolEntry);
        assertThat(schoolEntry).isLessThan(memberships);
        assertThat(memberships).isLessThan(phone);
    }

    @Test
    void everyCatalogLinkNamesAnIconTheIconPartialKnows() {
        // layout/icon.jte رندر می‌کند و برای نامِ ناشناس فقط یک <svg> خالی می‌دهد؛ غلطِ املایی
        // در NavCatalog بی‌صدا یک آیکنِ نامرئی می‌شود و کامپایل هم آن را نمی‌گیرد
        NavCatalog.groups().stream().flatMap(g -> g.links().stream()).forEach(link -> {
            String svg = render("layout/icon.jte", Map.of("name", link.icon()));
            assertThat(svg).as("icon of %s", link.href()).containsPattern("<(path|rect|circle)");
        });
    }

    @Test
    void dashboardShortcutsShareOneOrderedGrid() {
        String html = render("dashboard.jte", Map.of("model", dashboardModel(), "navbar", NAVBAR));
        String grid = html.substring(html.indexOf("class=\"shortcut-grid\"")).split("</section>")[0];
        assertThat(grid).containsSubsequence("href=\"/grades\"", "href=\"/attendance\"", "href=\"/exams\"")
                .doesNotContain("class=\"app-row\"");
    }

    @Test
    void shortcutsLetTheResponsiveGridSizeEachCard() {
        String html = render("dashboard.jte", Map.of("model", dashboardModel(), "navbar", NAVBAR));

        assertThat(html).contains("class=\"shortcut-grid\"").doesNotContain("is-6-mobile");
        assertThat(html.split("class=\"shortcut-cell\"", -1).length - 1).isEqualTo(NavCatalog.shortcuts().size());
    }

    @Test
    void schoolSpecificLinksCarryTheDisplayedSchoolAndTheQueueUsesItsCount() {
        String html = HtmlUtils.htmlUnescape(render("dashboard.jte", Map.of("model", dashboardModel(), "navbar", NAVBAR)));
        assertThat(html).contains("href=\"/school-feed?stories\" x-school-link", "href=\"/settings\" x-school-link",
                "href=\"/approval-queue\" x-school-link", "$store.nav.pending", "approval-retry", "data-shortcut x-school-link");
        assertThat(html).doesNotContain("dashboardMetric('homework-approvals/count'");
        assertThat(html).contains("href=\"/school-posts?stories\" x-school-link", "id=\"composer-title\"",
                "schoolPosts(true, false, true)", "id=\"inbox-panel\"", "id=\"profile-photo\"",
                "id=\"profile-phone\"", "notificationsPage(true)");
        assertThat(html.split("[$]dispatch[(]'compose-story'[)]", -1).length - 1).isEqualTo(2);
    }

    @Test
    void dashboardGuardsPublicationAndResetsCanceledStoryGestures() {
        String html = HtmlUtils.htmlUnescape(render("dashboard.jte", Map.of("model", dashboardModel(), "navbar", NAVBAR)));

        assertThat(html).containsPattern("<template x-if=\"!busy\">\\s*<a href=\"/school-posts[?]stories\"")
                .contains("@keydown.escape.window", ":closedby=",
                        "@beforeunload.window=\"guardComposerExit($event)\"", "@cancel.prevent=\"requestComposerClose()\"",
                        "@touchcancel.passive=\"touchStart = null\"", "زنده • ۲۴ ساعت");
    }

    @Test
    void theNavbarAndTheDashboardShowTheSelectedSchoolsCurrentYearInPersianDigits() {
        NavbarModel navbar = new NavbarModel("سارا", List.of(
                new NavbarModel.SchoolOption(1L, "مدرسه‌ی یک", List.of("SCHOOL_ADMIN"), Map.of(),
                        com.example.roshdeandishe.school.SchoolFacade.WeekStart.SATURDAY, "1405-1406",
                        java.time.LocalDate.of(2026, 12, 30), "sample"),
                new NavbarModel.SchoolOption(2L, "مدرسه‌ی دو", List.of("SCHOOL_ADMIN"))));

        String sidebar = render("layout/navbar.jte", Map.of("navbar", navbar));
        String dashboard = render("dashboard.jte", Map.of("model", dashboardModel(), "navbar", navbar));

        assertThat(navbar.schools().get(0).currentYearDisplay()).isEqualTo("۱۴۰۵-۱۴۰۶");
        assertThat(navbar.schools().get(1).currentYearDisplay()).isNull();
        // فقط مدرسه‌ای که سالِ جاری دارد برچسب می‌گیرد
        assertThat(sidebar.split("app-year-tag", -1).length - 1).isEqualTo(1);
        assertThat(sidebar).contains("۱۴۰۵-۱۴۰۶");
        assertThat(HtmlUtils.htmlUnescape(dashboard))
                .contains("x-show=\"$store.nav.selectedSchoolId === 1\"")
                .contains("Calendar.formatDate('2026-12-30')", "href=\"/s/sample\"")
                .doesNotContain("new Date()")
                .contains("سال تحصیلی جاری: <span dir=\"ltr\">۱۴۰۵-۱۴۰۶</span>")
                .contains("$store.nav.selectedSchoolId === 2 && $store.nav.selectedRole")
                .containsOnlyOnce("سال تحصیلی جاری: <span");
    }
}
