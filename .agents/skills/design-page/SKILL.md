---
name: design-page
description: Mandatory workflow before creating or substantially restructuring any Roshdeandishe web page. Use whenever the task involves a new .jte page template, a new page controller in the web module, or reshaping an existing page's layout/flow — including phrasings that never say "page," like "add a screen for X," "build the teacher view," "let admins manage Y," or "make a UI for Z." Forces design decisions to be made explicitly and in order BEFORE any JTE or JS is written. For reviewing existing pages, use ux-review instead.
---

# design-page — Roshdeandishe page design workflow

Pages built without this pass tend to drift: invented spacing, a second accent color, a Toast that doesn't exist, `margin-left` in an RTL app, a notice area screen readers never announce. This skill exists so every page is designed task-first and lands looking like a sibling of the existing pages.

**Evidence:** Start with `openspec/project.md` and confirm current behavior in source and tests. Use the relevant OpenSpec change, `UX_ROADMAP.md` §2, and `DESIGN.md` for design decisions. Report conflicts you find.

If the page belongs to a module that doesn't exist yet, STOP and apply `.agents/skills/new-module/SKILL.md` first. Come back here for the page after the module pass resolves codes and boundaries.

## Step 0 — Read before designing

- DESIGN.md (tokens §2, typography table §3, color rules §4, component inventory §5, interaction additions §6).
- UX_ROADMAP.md §2 — the binding shared patterns (layout/navbar wiring, tenant selection, CSRF, error/success display, role labels, code placement).
- The `:root` token block at the top of `src/main/resources/static/css/app.css` — the only source of token values.
- One existing page as reference: `dashboard.jte` + `DashboardPageController` (DESIGN.md §10), or the closest sibling to what's being built (e.g. `students.jte` for another management table).

## Step 1 — Frame the task (write these down; they go in the spec)

- **User goal:** one sentence, from the user's side of the screen — what a person accomplishes here, not what the system does.
- **Primary device and context:** who is holding what, where, and under what pressure — e.g. "teacher, phone, one hand, during class, under a minute"; "principal, desktop, focused session, many records." Parents almost always arrive on a phone. This decides whether the page is **mobile-first** or **desktop-first**, and Step 6 depends on it.
- **Frequency of use:** one-off (registration, setup), occasional, or repeated daily (attendance, grade entry). Step 3 depends on it.
- **Role(s) and access:** which roles use this page; the exact `@RequiresModule` / `@RequiresPermission` codes its API calls need (both, in order — never one). If no existing permission code fits, that's a domain decision to raise, not a code to invent here.
- **Owning surface:** cross-module product page controllers live in `web/controller/`. Auth and identity page controllers live in `iam/controller/`. The data API lives in the owning domain module’s `controller/` package. Name both.
- **Navigation:** which `web.model.NavCatalog` group the page's link joins, for which selected (display-only) roles it's visible, and for which of them it also gets a dashboard «دسترسی سریع» card — every management page is reachable from the sidebar, no orphan URLs (UX_ROADMAP §2); the sidebar and the dashboard cards both render from NavCatalog, so add the link there and nowhere else. Link visibility may follow the selected role; enforcement stays server-side only. Exception: one-time bootstrapping pages (the `/schools/new` precedent) link from their entry-point flow instead of the navbar — say which case this is.

## Step 2 — Hierarchy and the primary action

- State the information hierarchy top-down: what a user must see first, second, third. If everything is equally important, the framing in Step 1 is wrong — go back.
- Name the single primary action as a Persian verb (DESIGN.md §8) and place it at inline-end of the page header. Everything else is secondary (plain/`is-light` buttons or a dropdown).
- A page with two primary actions is two pages (or one page + a modal).

## Step 3 — Workflow shape

- Prefer a page over a modal; prefer a modal over stacked modals (max one open — a modal-in-a-modal flow is a page).
- Tables: text filter + client-side pagination when they can exceed 25 rows; search/filter at inline-start of the table toolbar.
- Long forms — decide by **frequency of use** (Step 1), not field count alone:
  - **One-off or occasional** forms over ~8 fields become Alpine-driven steps on one page — there is no Wizard component and no multi-page wizard pattern.
  - **Repeated daily data entry** (attendance, grades, bulk updates) stays on one screen: an editable table or a single dense form, keyboard-friendly (Tab/Enter moves forward), one save. Steps slow down people who do this every day.
- Never hide or disable UI by permission (resolved convention, UX_ROADMAP §3): a control the current role can't use stays visible and 403s into the shared permission-denied notice. The only permission-shaped visibility in this app is the navbar link's selected-role rule (Step 1). Do not add client-side role-gating of forms or buttons. Because this convention lets users hit 403s, the permission-denied message must be actionable (see Step 5).

## Step 4 — Component plan (compose, don't invent)

- List the templates/partials used: always `layout/main.jte` (+ `scripts` param for any page JS — never a duplicated `<head>`), `layout/navbar.jte` via `NavbarModelAssembler`, then Bulma primitives (box, table, notification, modal, tag, pagination, form controls).
- Typography only from the DESIGN.md §3 table. Spacing: Bulma helpers, or `--space-*` tokens in external CSS — never a raw px value.
- If a fragment is being written for the third time across pages, extract a shared `.jte` partial now and record it in DESIGN.md §5. First and second time: keep it inline.
- A component that doesn't exist (Toast, Drawer, DataGrid, icon…) is a design-system change: flag it as a separate decision, do not build it inside the page task.

## Step 5 — States (all decided before coding)

- **Initial load:** while the page's first data fetch is in flight, show a loading indicator in the content area (e.g. `is-loading` on the table's container or a short progress message) — never render the empty state before the first response arrives, or users briefly see "nothing here" and believe it.
- **Empty:** teaches — says what belongs here and shows the action that creates the first item. Never a bare "no data."
- **Action loading:** `is-loading` on the triggering control for >300ms operations; a progress message for >2s.
- **Error:** ProblemDetail parse → `notification is-danger` in the page section's single notice area (try/catch — some failures are plain text).
  - Wording: say **what happened and what the user can do next**. Network/5xx errors offer a retry («تلاش دوباره») where the operation is safe to repeat.
  - Decide whether this page needs the two-kinds-of-403 split: pages behind an entitled module distinguish `ModuleNotEntitled` from `PermissionDenied` via the `ProblemDetail.type` suffix and block the page body with distinct Persian messages — reuse the `classifyError` pattern from `finance.js`/`expenses.js` verbatim, don't reinvent it.
  - Permission-denied messages tell the user who can grant access (e.g. the school admin), not just that access is denied.
- **Validation:** inline at the field (`is-danger` + `help is-danger`) AND summarized in the notice area on failed submit. Never hidden. **A failed submit never clears what the user typed.**
- **Long and edge data:** decide how long Persian names/titles behave (wrap vs. truncate with the full value in `title`), and what happens with a single item vs. hundreds.
- **Success:** every successful mutation shows a Persian `is-success` notice whose wording echoes the button's verb (ایجاد → ایجاد شد).

## Step 6 — RTL, mobile and accessibility

**RTL and locale**
- The layout sets `lang` and `dir` from the request locale. Verify the default Persian RTL view and give Latin data (emails, IDs, tokens, phone numbers) local `dir="ltr"`.
- Use `window.Calendar` for locale-aware date and digit display and the selected school’s week start. Keep dates and digits ISO Gregorian and ASCII in API data and client state. Normalize Persian and Arabic-Indic digits before validating numeric input.
- Any custom CSS uses logical properties only (`margin-inline-end`, not `margin-left`; `text-align: start`, not `left`). Positional words in the spec are inline-start/inline-end.

**Mobile**
- Touch targets ≥44px come from `app.css` globally — don't undo them with `is-small` on touch-first controls.
- If Step 1 says **mobile-first**: design the 375px layout first — primary action reachable with the thumb, tables become stacked cards or keep only the 2–3 columns needed for the task, no horizontal page scroll, inputs use the right `inputmode` (numeric keyboard for numbers).
- Otherwise: state how the page degrades on a narrow viewport (which columns a table drops, whether the toolbar wraps) — one sentence is enough, but it must exist.

**Accessibility**
- The page's notice area has `role="alert"` (errors) or `aria-live="polite"` (success/info) so dynamically inserted messages are announced.
- Every input has a real `<label>` (placeholder is not a label); inline errors are tied to the field with `aria-describedby`.
- Modals: focus moves into the modal on open, Esc closes it, focus returns to the control that opened it.
- Focus stays visible (don't remove outlines); text meets 4.5:1 contrast with the DESIGN.md tokens; meaning is never carried by color alone (pair `is-danger` with text).

## Step 7 — Data contract

- List the API endpoints called, and confirm each page follows the tenant pattern: read `selectedSchoolId` from localStorage, send `X-School-ID` on every call, `X-XSRF-TOKEN` on every mutation, reload on the navbar's `school-changed` event.
- The pattern above is the management-page contract. Self-service pages (`/api/me/**` — e.g. a future `/my-invoices`, or student web-channel pages) may not fit it verbatim (own-data endpoints, exam-take token instead of the admin header pattern) — decide the deviation explicitly in the spec rather than cargo-culting the admin wiring.
- JS placement per the 2026-07-05 rule: anything with `fetch`, a regex, or ~10 lines moves to `static/js/<page>.js` as an `Alpine.data` component registered on `alpine:init`; small expressions stay inline.

## Step 8 — Only now, write the code

JTE template + page controller + (if needed) the `Alpine.data` file. Follow the plan exactly; a deviation discovered while coding goes back through the relevant step, it doesn't get improvised.

## Step 9 — Self-check before presenting

This checklist is design-only and does NOT replace UX_ROADMAP §5's per-slice definition of done — run that too before calling the slice finished (navbar link, integration test, ModularityTests, mobile-viewport check, and relevant OpenSpec/current-doc update when behavior changes). Design additions:

- [ ] Typography classes ⊆ DESIGN.md §3 table; no raw px spacing.
- [ ] Exactly one accent on screen; danger only on destructive/error.
- [ ] One primary action, inline-end of the page header.
- [ ] No physical direction properties in new CSS:
      `grep -nE 'margin-(left|right)|padding-(left|right)|border-(left|right)|\b(left|right)\s*:|text-align:\s*(left|right)|float:' <new css files>`
- [ ] Dates and digits follow the display locale, weekly views follow the school’s week start, and serialized values use ISO Gregorian dates and ASCII digits.
- [ ] All states from Step 5 exist and are reachable, including initial load; a failed submit keeps the user's input.
- [ ] Error and permission-denied messages say what to do next.
- [ ] Notice area is announced (`role="alert"` / `aria-live`); every input has a label; modal focus handling works with the keyboard alone.
- [ ] `<head>` untouched; page assets go through the layout's `scripts`.
- [ ] No `alert()` / `confirm()`; destructive actions confirm via modal.
- [ ] Both access-check annotations on every protected endpoint touched.
- [ ] **Visual check:** the page was rendered and looked at (screenshot) at 375px and 1440px, with real-length Persian data, in empty, loading, error and filled states.
- [ ] The relevant OpenSpec change captures the Step 1–7 decisions and the four moments check (DESIGN.md §9). Include the short spec in the PR or commit description when the work calls for one.

## Boundaries with other skills

- **new-module wins first:** no page for a module that has not been through `.agents/skills/new-module/SKILL.md`.
- **ux-review is for existing pages:** use it to audit pages already built; use this skill to build or restructure one. Findings from ux-review that require a redesign come back through this workflow.
- **Out-of-repo artifact builders** may use different stacks for throwaway explorations, demos, or promotional pages. Their React/Tailwind/shadcn components must not appear in Roshdeandishe. For prototyping a Roshdeandishe page, prefer a plain single-file HTML artifact using Bulma classes with the `app.css` token block pasted in.
- **Theme-generation tooling** must not restyle Roshdeandishe pages or prototypes. The design system's tokens are the only product theme, and the one-accent rule excludes multi-color palettes.
