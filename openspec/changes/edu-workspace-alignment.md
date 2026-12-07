# Edu workspace alignment

Status: implemented. Verified with local Maven and Chrome checks.

The [published edu workspace](https://remix-school-project-9861.ai.studio/) and
[edu source repository](https://github.com/MEYSAMgh1370/edu) supply the layout and
component styles. The reference defines these primarily in `Sidebar.tsx`,
`Navbar.tsx`, `PageHeader.tsx`, and `DashboardView.tsx`. PR 168 adopted the slate canvas, cards, and teal greeting. The toolbar placement, navigation density, and dashboard hierarchy still differed.

- **Goal and access.** Signed-in school members can see which school and role they are using, scan their school information, and reach the relevant management or self-service pages. The web dashboard controller, navbar assembler, navigation catalog, and each domain endpoint keep their existing access rules.
- **Hierarchy.** On desktop, a full-width toolbar carries the school, academic year, role, and account controls. The sidebar starts below it and exposes its groups by default. The dashboard starts with the personal greeting and current school context, followed by available overview cards and quick access. The existing featured «دفتر نمرات» shortcut retains its role-dependent placement as the primary dashboard action for users who see it.
- **Components and states.** Reuse the existing JTE layout, Bulma primitives, icons, setup checklist, and live attendance, tuition, and upcoming-event cards. The reference's stories, approval queue, and sample chart data have no equivalent dashboard contract. Existing role, empty, loading, error, and validation states stay with their data and actions.
- **Responsive layout.** Keep the mobile drawer and its school/role actions. Let the welcome details wrap and stack overview cards at narrow widths. Use logical directions and keep the existing locale-driven language, date, and number handling.
- **Data.** Retain the selected-school storage and event, server-rendered permission gates, and existing dashboard fetches for upcoming events and the timetable.
- **Acceptance.** Check the live authenticated dashboard and one shared page on desktop and mobile. Verify role and school controls, active navigation, sidebar group defaults and persistence, and the existing dashboard render and flow tests.
