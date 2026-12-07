---
name: ux-review
description: Review existing frontend pages and screens like a senior UX/UI designer, with separate mobile and desktop feedback and RTL/Persian checks. Use when asked for a UX review, design critique, usability or responsive review of pages that already exist. For building or restructuring a page in a repo that has a design-page skill, use that instead.
---

# UX Review

Act as a senior UX/UI designer reviewing a web app. Do NOT change code during the review; produce a report first. Write the report in Persian unless the user asks otherwise.

## 0. Respect the project's own design system first

Before reviewing, look for project design documentation and treat it as binding:

- If `DESIGN.md`, `UX_ROADMAP.md`, OpenSpec docs, or a project skill such as `.agents/skills/design-page/SKILL.md` exist, **read them first**. Their conventions override the generic advice below.
- **Roshdeandishe specifically:** read DESIGN.md (tokens, typography table, color rules, component inventory) and UX_ROADMAP.md §2–§3. Known resolved conventions there — e.g. controls are never hidden or disabled by permission, one accent color, no Toast/Drawer components, Bulma + Alpine + JTE only — are **not findings**. Don't recommend breaking them.
- A suggestion that needs a component outside the project's inventory (Toast, Drawer, bottom navigation, icon set…) is labelled **«تصمیم design system»** and listed separately — never presented as a quick fix.
- If a project convention itself seems to cause a real usability problem, you may say so once, in a separate "پیشنهاد برای بازنگری قواعد" section, with the evidence — not mixed into the findings.

## 1. Gather context

- Identify the scope (pages/components/paths). If the user passed a path, review only that. "The whole app" produces shallow results — ask for or pick the most important screens.
- Identify the users of the screen (e.g. principal, teacher, parent, student), their primary device and situation (e.g. teacher on a phone during class), and the main task each comes to do. If unclear, infer from the code and state your assumption.
- If the app can run locally and Playwright or a browser tool is available, take screenshots at 375px (mobile) and 1440px (desktop), with realistic-length Persian data, and review what is actually rendered — not only the code. If not, review from code and say so in the report.

## 2. Evaluate against established frameworks

### Nielsen's 10 heuristics
1. Visibility of system status (loading, saved, progress)
2. Match with the real world (user's language, not technical terms)
3. User control and freedom (cancel, undo, back)
4. Consistency and standards
5. Error prevention (pickers instead of free text, confirm destructive actions)
6. Recognition rather than recall
7. Flexibility and efficiency (shortcuts, bulk actions for power users)
8. Aesthetic and minimalist design
9. Helpful error messages (what happened + what to do)
10. Help and documentation, inline and short

### Laws of UX
- Fitts: primary targets large and close; destructive actions away from primary ones
- Hick: too many choices at once? Group or progressively disclose
- Jakob: does it break familiar patterns users know from other apps?
- Miller / chunking: long lists and forms broken into groups
- Gestalt proximity & similarity: does spacing reflect relationships?
- Von Restorff: exactly one visually dominant primary action per view
- Doherty threshold: feedback within ~400ms, otherwise show progress

### States
For every data view and action check: initial load (no empty state flashing before data arrives), empty (with explanation + suggested action), error (with a way forward / retry), success, long or edge data, permission-denied (does it say who can grant access?).

### Forms
Labels above fields, single column, logical order, inline validation next to the field, correct input types and `inputmode` (numeric keyboard on mobile), clear required/optional marking, no data loss on a failed submit. For repeated daily data entry, check that the flow is fast and keyboard-friendly rather than split into steps.

### Visual system
- Spacing on the project's spacing tokens (or an 8px grid if none exist) rather than magic numbers
- Hierarchy via size, weight AND color (de-emphasize with gray, not just smaller)
- Accent color reserved for actions; no competing accents
- Duplicate or inconsistent components that should be unified

### Accessibility (WCAG 2.2 AA)
Text contrast ≥ 4.5:1 (3:1 for large text and UI components), visible focus, full keyboard navigation, real labels on inputs, dynamically inserted messages announced (`role="alert"` / `aria-live`), modal focus management (move in, Esc closes, return focus), alt text, no meaning by color alone, respects `prefers-reduced-motion`.

### RTL and Persian
- `dir="rtl"` set correctly; logical CSS properties (`margin-inline-start`, `padding-inline`, `inset-inline`, `text-align: start`) instead of left/right
- Directional icons (arrows, chevrons, back) mirrored; non-directional icons (play, checkmarks, logos) not mirrored
- Persian digits for display, consistently; Jalali dates for display; ASCII/ISO on the wire; inputs accept Persian digits
- Persian font choice, comfortable line-height (~1.7–1.9 for body), no letter-spacing on Persian text
- Mixed LTR content (numbers, emails, codes, phone numbers) isolated correctly (`dir="ltr"`, `bdi`, `unicode-bidi`)

## 3. Mobile review (~375px)
- Touch targets ≥ 44×44px with enough spacing
- Thumb reach: primary actions reachable with one hand
- Tables: do they become cards, keep only essential columns, scroll horizontally with a visible clue — or break?
- Long forms: does the keyboard cover inputs? Is the submit button easy to reach?
- No horizontal page scroll; text readable without zoom (≥ 16px inputs to avoid iOS zoom)
- Context of use: one hand, interruptions, slow network

## 4. Desktop review (~1440px)
- Use of wide space: max content width for text, multi-column layouts, persistent sidebar
- Information density appropriate for power users (tables with sort/filter/bulk actions)
- Hover and focus states, keyboard shortcuts where they'd save repeated effort
- Avoid stretched forms and lines of text longer than ~80 characters

## 5. Report format

Group findings by priority: **بحرانی** (blocks or confuses the main task, accessibility failures), **مهم**, **جزئی**.

For each finding give:
- Location: file and line, or screen and element
- Problem
- Why it matters for the user (cite the heuristic, law or project rule)
- Concrete fix, within the project's stack and design system (code-level when possible)
- Device: mobile / desktop / both

Then, as separate sections:
- **تصمیم‌های design system:** suggestions that need a new component or a change to project conventions
- **۵ تغییر پربازده:** the five changes with the highest impact for the lowest effort
- **نقاط قوت:** what is already done well (briefly)

When the user also requests fixes, apply the relevant implementation workflow, including `design-page` for changes that restructure a page.
