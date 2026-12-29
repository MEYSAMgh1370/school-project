# Edu workspace alignment

Status: earlier alignment work implemented. Verified with local Maven and Chrome checks.
The [Edu web design specification](edu-web-design.md) supersedes the visual
decisions below, including featured shortcuts and drawer-only navigation on
phones. The record below describes successive changes. See the [current web
UI](../specs/current-system.md#web-ui) for the combined result.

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

## Follow-up — current published workspace (implemented)

Match the signed-in desktop and mobile workspace to the published light and dark views.
Use a persistent theme control, stories before the greeting, a pending homework
notice for reviewers, existing summaries and charts before shortcut tiles, and
a collapsible invitation form and role filters on the members page. The earlier
absence of stories and approvals described above is historical. Keep existing
API checks, role selection, empty states and school switching. Verify JTE output,
theme switching, narrow layouts and stale responses after a school change.

Group navigation by management, education, assessment, finance, school and
services in the shared catalog. Keep every link and its permission rules.

### Review follow-up

Discard member drafts and stale responses when the selected school changes.
Count distinct user IDs, derive filters from listed memberships independently
of role administration, and retain an accessible account name on narrow screens.

### Review corrections — implemented

The two-tab check opened another school's publisher. The membership render test lost
its separate activation label. The dashboard reads the complete review queue,
renders 30 wide columns, and uses the device date. Long roles clip member actions.

- Daily use on phones and desktops should keep school actions with the displayed
  school, including new tabs. Preserve the existing navbar membership check, role
  gates and plain links. Use the same school-local day as attendance.
- On /people show membership and account state independently. Let long text wrap.
  Add and invite in one authenticated IAM request under MEMBERSHIP_MANAGE, preserving
  the existing create and resend APIs, notification and manual activation fallback.
  A school switch discards the old response, while the original request can complete.
- In the existing JTE layout show stories, greeting, «بررسی و تأیید تکالیف», live
  summary cards, compact charts, then equal-width shortcuts. Use the published
  design, readable button contrast, stacked phone cards and accessible values.
  Preserve the 30-day attendance data with a recent seven-day view and paging.
- Use tenant-checked GETs with the corresponding list permissions. ACADEMIC
  owns pending review counts (APPROVAL_QUEUE_MANAGE), active student and occupied
  class counts (STUDENT_VIEW), and recorded numeric grade averages by course
  and term (GRADES_EDIT, same year visibility as the grade book). EXAM owns
  currently open collective exam counts (EXAM_VIEW). Keep student/parent grades
  separate. Do not fetch rosters for statistics or introduce viewer tracking.
- Hide unavailable cards, expose recoverable errors with retry, clear stale results
  and retain role-specific empty states. No migration. Verify scoped counts, access,
  invitations, JTE rendering, stale requests, two-tab navigation and long Persian
  content at phone and desktop widths.
