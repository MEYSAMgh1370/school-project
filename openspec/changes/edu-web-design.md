# Edu web design specification

Status: selected visual direction for the JTE website. Implementation is partial.
The [published Edu app](https://remix-school-project-9861.ai.studio/) defines the
target. The [current system](../specs/current-system.md#web-ui) describes what
works today. The [first alignment](edu-workspace-alignment.md) records earlier work.
Use the [screen checklist](edu-web-parity.md) to plan and verify the remaining changes.

## Authority and scope

Use the published screen for layout, copy, control placement, responsive changes
and interaction. Use the [Edu components](https://github.com/MEYSAMgh1370/edu)
to resolve details when they agree with the screen. This supersedes conflicting
web styling rules in the October canvas, roadmap, older changes and page guides.
Apply the shared styles to local routes without a matching screen. Mark those as
extensions in comparisons. Native Android, print formats and API contracts keep
their own specifications.

The reference was inspected in Persian RTL at desktop and phone widths, in both
themes, including the administrator menu and five role previews. Dimensions
below are CSS pixels at the default font size. The published app can change.
Record the reference capture, viewport, role, theme and state with each comparison.

## Shared appearance

| Element | Visual target |
| --- | --- |
| Surfaces | Slate-50 canvas, white toolbar, sidebar and cards, slate-200 separators. Dark canvas near `#0b0f19`, raised surfaces `#151e2e`, darker inset controls near `#0f1728`. Use a hairline border and a light shadow on cards. |
| Text | Self-hosted Vazirmatn for Persian. Slate-900 headings, slate-700 body, muted slate captions. Use light headings and subdued light captions in dark mode. Isolate email, identifiers, phone numbers and URLs in LTR. |
| Color | Teal-600 for selected navigation and main actions, teal-700 on hover, pale teal active chips. The greeting runs from teal-800 at the right to teal-600 at the left. Amber marks review, rose marks live/urgent items, blue marks attendance, emerald marks receipts, purple marks exams. Use matching tinted icon backgrounds and outline SVGs. |
| Type | Page title 18px at narrow widths, 24px from 640px, weight 900. Greeting 20/24px, weight 700. Section titles 14–16px bold. Navigation and table text 12/14px. Compact labels 12px, secondary annotations 10–12px. Preserve Persian line height and wrapping. |
| Shape | 8px for small toggles, 12px for buttons, fields, rows and shortcut tiles, 16px for panels, 24px for the story panel. Circular avatars and thumbnails. Use pills for badges and the role selector. |
| Rhythm | 24px between dashboard sections. Typical panel padding 20px, filter bars 16px, greeting 24px. Use 8–12px within control groups. Leave sufficient room for focus rings and longer translated labels. |

Use a persistent light/dark choice shared by header, menu and appearance controls.
Check both themes including dialogs, fields, hover, pressed, disabled and focus.
Keep visible keyboard focus, accessible names, readable contrast and usable touch
targets. Document any necessary departures from the reference, including darker
button fills for white text. Preserve reduced motion and keyboard equivalents.

## Shell and breakpoints

| Viewport width | Main inset per side | Navigation | Summary columns | Chart columns | Shortcut columns |
| --- | ---: | --- | ---: | ---: | ---: |
| below 640 | 12 | 288px right drawer and bottom bar | 1 | 1 | 2 |
| 640–767 | 24 | 256px right drawer and bottom bar | 2 | 1 | 3 |
| 768–1023 | 24 | 256px inline sidebar | 2 | 1 | 4 |
| 1024 and above | 32 | 256px inline sidebar | 4 | 2 | 6 |

- Keep the 64px toolbar sticky across the viewport. Center its inner row and
  the main column independently, each capped at 1280px including padding. Use
  12px toolbar side padding below 640px and 24px from 640px. The sidebar starts
  below the toolbar on desktop. Mirror logical positions for an LTR locale.
- In RTL, read from the right across the graduation-cap home tile, school,
  year badge and role to the public portal, badged bell, theme, avatar with
  name and «ویرایش پروفایل», and separate sign-out. Compact the school and
  role controls on phones. Retain the bell, theme, avatar and sign-out.
  Full school and role names remain available in the drawer.
- The bell opens an anchored notification panel over the current screen.
  Include unread count, refresh, category tabs, dated items and the relevant
  destination. The avatar opens a profile dialog. Return focus to the trigger
  on close. Match the reference's form and photo preview as the corresponding
  capabilities become available.
- The desktop menu starts with «پیشخوان اصلی». Follow with «مدیریت و کاربران»,
  «آموزش و کلاس‌ها», «آزمون و محتوا», «امور مالی و حسابداری» and «تقویم و سامانه».
  Use muted headings, 12px horizontal inset, 36px desktop rows, icons, teal
  selection, contextual badges and a theme switch at the foot. Keep additional
  authorized routes reachable through their group or related screen.
- Below 768px add the page position, dots and «ورق بزنید» above the content.
  Show a floating five-item bar with 48px minimum item height, 16px radius,
  512px maximum width and 12px bottom inset (16px from 640px). Reserve 96px
  below content and clear safe areas. Support tap and horizontal page gestures.
  Keep table scroll, story gestures, open dialogs and unsaved edits safe.

The first and last destinations are «پیشخوان» and «منو». The middle three in
RTL order follow the selected role. Use permitted equivalents from the navigation
catalog. For custom roles compose from their existing destinations. A role switch
changes presentation only.

| Role | Second | Third | Fourth |
| --- | --- | --- | --- |
| School administrator | صف تأیید | دانش‌آموزان | امور مالی |
| Teacher | تکالیف | حضور و غیاب | آزمون‌ها |
| Finance | شهریه | نظرسنجی | هزینه‌ها |
| Student | تکالیف | کارنامه | آزمون‌ها |
| Guardian | تکالیف | کارنامه | شهریه فرزند |

## Dashboard

The daily task is to identify the school and role, see what needs attention,
then reach the next action. Use this order for a populated administrator view.

1. **Stories.** A compact school heading, live 24-hour badge, audience summary
   where authorized, segmented «حلقه‌ای» and «کارت‌ها و انتشار» controls and a
   publisher action. Below a divider, start the scrolling strip with a dashed
   add circle for publishers. Use cropped circular covers, distinct rings and
   short titles. Card mode shows author, time, media, title, caption and available
   actions. Open a composer over the current page with a preview, media selector,
   title, description, audience, cancel and publish. Keep the viewer's progress,
   previous/next, close and failure recovery. Additional publication channels and
   audience tracking require separate decisions.
2. **Greeting.** Put the school-local date and academic year in a small translucent
   label above the greeting, then the role and school. Pair a translucent settings
   action with a contrasting quick entry to reports/classes where available.
   Stack the two sides below 768px.
3. **Review and role context.** Use an amber panel with an icon, pending count,
   urgency tag, short explanation and review action. Stack below 640px. Match
   the count and wording to items the reviewer can actually open. Teachers see
   «کلاس‌های من» with grade and attendance actions. Students see their summary,
   guardians the linked child's summary. Keep multiple children distinguishable.
   Preserve setup guidance for schools with incomplete onboarding.
4. **Metrics.** In RTL order show students/classes, today's attendance, annual
   tuition collection, open online exams. Use 16px gaps, compact labels, tinted
   icons, bold numbers and short units. Hide unavailable metrics and distinguish
   unrecorded attendance from zero. Keep the current finance unit contract.
5. **Charts.** Grade performance on the right, attendance on the left, 20px
   gap. Each card has an icon, title, subtitle, segmented switch, plot and
   summary footer. Match the filled grade curves and comparison line, with
   «به تفکیک دروس» and «سیر زمانی نوبت‌ها». Attendance switches between
   «هفتگی» stacked bars and «توزیع کل». Expose values without hover. Preserve
   access to historical dates and personal results. Comparisons, categories
   and footers must be supported by the selected school's data.
6. **Quick access.** One «دسترسی سریع به امکانات سامانه» grid, 12px gaps.
   Each tile has a centered tinted icon above a bold 12px label, with an
   optional corner badge. Keep equal sizes across partial rows. Start the
   administrator grid with grades, attendance, exams and homework. Continue with
   question sheets, question bank, timetable, study plans, surveys, tuition,
   expenses, review queue, members, calendar and public portal where authorized.
7. **Events and portal.** At 1024px use a two-thirds events panel and one-third
   portal panel, with 24px gap. Stack below that. Include event type, description,
   date and calendar link. Show the real public URL, copy feedback and open
   action when the school has a public address.

## Interior and public screens

- **Page header.** One wrapping title, adjacent optional count and muted context
  line. Group secondary actions and the main action opposite the title. Stack
  below 768px. Separate the header with a rule and 16px spacing, 24px from 640px.
- **Records.** Use a separate search/filter card. Stack search above horizontally
  scrollable chips on phones. Put data in its own rounded panel with a tinted
  header, thin row rules, compact labeled states and aligned actions. Contain
  wide tables inside the panel. Keep tabbed workflows, selectors and summaries
  in the same order as the corresponding published screen.
- **Members.** «اعضا و کادر مدرسه», distinct member count, school subtitle,
  export menu and «افزودن عضو جدید». Display identity and join date, role,
  contact, account status, activation and operations in six RTL columns. Keep
  disabled membership and activated account distinguishable. Use a single add
  dialog with clear cancel, submit, validation, invitation outcome and focus return.
- **Public school page.** Use the school identity header, introduction hero,
  entry actions, approved public sections and contact area. Preserve sign-in and
  activation paths. Only explicitly published data may appear on this page.

## Implementation and acceptance

Keep the JTE layout, Alpine, Bulma, vendored assets and [frontend conventions](../conventions.md#frontend).
Data and actions follow existing permissions, module entitlements, school and year
scope, CSRF, locale, accessibility and privacy contracts. Maintain a usable loading,
empty, no-access, error/retry and success state. Preserve the active school across
tabs and discard stale responses. No schema or data-policy change follows from a
visual example. Treat missing capabilities separately in the [backend roadmap](edu-backend-roadmap.md).

Compare matching captures at 375×812 and 1440×950, plus both sides of 640, 768
and 1024px. Use the same browser, zoom, fonts, theme, school, role, locale, data
and menu state. Wait for fonts, media and charts. Compare headings, bounds,
gaps, colors, icons, wrapping, scroll regions and control states by overlay.
Record the remaining differences per screen, including unavailable data. An
exact visual match requires no unexplained differences in the compared states.
Check keyboard and touch flows separately. A screenshot cannot prove a workflow.

For a quick check, these approximate top edges were visible in the published
administrator dashboard with the default school, four story covers, the
pending notice and no open overlays. Scrollbar width and wrapping affect
these observations. Use them to detect spacing drift with matching content.

| View | Landmarks measured from the viewport top |
| --- | --- |
| 1440×950 light | Stories 97px, greeting 324px, review 481px, four metrics 591px, two charts 736px. |
| 375×812 dark | Page switcher 76px, stories 112px, greeting 382px, review 660px. The floating bar sits over the scrolling content. |
