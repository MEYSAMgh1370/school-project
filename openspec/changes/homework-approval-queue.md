# Homework approval queue

Status: implemented 2026-12-07.

## Review follow-up

- Require an active account at approval, apply the same whitespace rules to all history search fields, and reuse the server's history cutoff during pagination. Regression tests cover suspension, a title copied with nonbreaking whitespace, and a decision added between page requests.
- Revalidate the author's current class and homework permission before approving. A failed eligibility check leaves the round pending and keeps the assignment private. Reviewers can still reject the round.
- When a teacher revises the assignment text, preserve the stored deadline unless the teacher changes its date or time.
- Load reviewer history in bounded pages of summaries and fetch the snapshot when a reviewer opens a decision. Apply the title, class, author, and reviewer search across history before pagination. Keep the existing list response available to clients that already use it.
- Exercise approval after timetable removal and permission revocation, title-only revision across a clock change, and paging, search and tenant scoping of decision history.

## Baseline

The [edu backend roadmap](edu-backend-roadmap.md) starts the approval queue with homework. The [class homework change](class-homework.md) allows a teacher to publish directly. `HomeworkController` requires the `ACADEMIC` entitlement and `HOMEWORK_MANAGE`. `HomeworkFacadeImpl` enforces authorship and current teaching assignment. The student API only returns homework with a publication timestamp, and `HomeworkFlowIntegrationTest` exercises that boundary.

The [published edu reference](https://remix-school-project-9861.ai.studio/) shows separate queue and decision-history views. Its reviewer reads the submitted material, can add a note, and can approve and publish, request changes, or reject. It requires a note for change requests and rejections. The reference identifies school administrators as the default reviewers and `APPROVAL_QUEUE_MANAGE` as a permission schools can delegate through custom roles.

## Workflow

- An author submits an unpublished class assignment for review. Students can see it only after publication. The existing class, enrollment, and entitlement checks apply to the author and student flows.
- A reviewer opens the assignment and sees its title, instructions, class, author, and deadline. Approval publishes the homework and records the decision in the same transaction. Requesting changes returns the assignment to the author so they can revise and resubmit it. Rejection closes the request.
- History records each decision against the corresponding submission to the queue, with the reviewer, time, outcome, and note. A later revision preserves the earlier decision. The author can read the decisions on their own assignment. Reviewers can read history for their school.
- The workflow belongs to `academic`. Flyway `V38` adds the school setting and `V39` adds review records with school-scoped assignment references. Existing publications carry their original publication timestamps.

## Publication and review policy

- Schools opt in through a homework setting on `/settings`, managed by `SCHOOL_SETTINGS_MANAGE`. The default is off, including for existing schools. The setting applies to unpublished homework when the author takes the publication action. Homework already in review continues through that workflow if the setting is turned off.
- Review requires the `ACADEMIC` entitlement and `APPROVAL_QUEUE_MANAGE`. `SCHOOL_ADMIN` receives the permission by default and schools can grant it to custom roles. A reviewer cannot decide an assignment they authored, even if they hold multiple roles.
- The author can submit the existing draft, or revise the title, instructions, and deadline when resubmitting after changes are requested. Each submission creates a new review round. Published assignments and rejected requests are closed to new rounds. A rejection still leaves the record and its history visible to the author.

## API

- School settings expose `homeworkApprovalRequired` in `GET /api/admin/schools/{schoolId}/settings` for holders of `SCHOOL_SETTINGS_MANAGE`. `PUT /api/admin/schools/{schoolId}/settings/homework-approval` accepts `{"required":true}` or `{"required":false}` and returns the saved boolean.
- Author routes under `/api/admin/schools/{schoolId}/homework` add `GET /publication-policy`, `PUT /{assignmentId}/review`, and `GET /{assignmentId}/reviews`. The submission takes an empty object for a first review or the previous review ID and the revised title, instructions, and deadline after a change request. The assignment list and author mutations return the current review status and round ID. The direct publication endpoint continues to publish when review is optional and the assignment has not entered the queue.
- Reviewer routes under `/api/admin/schools/{schoolId}/homework-approvals` list pending submissions by default and accept `PUT /{reviewId}/decision` for `APPROVED`, `CHANGES_REQUESTED`, or `REJECTED`. The round ID ensures a stale tab cannot decide a resubmission. Requests for changes or rejection require a note, and notes have a 2,000-character limit. Approval returns `409 homework-author-ineligible` if the author’s account is suspended, they no longer teach the class, or they no longer hold `HOMEWORK_MANAGE`.
- The reviewer page uses `GET /history?page=0&size=25&q=` for decision summaries, newest first. The page number is zero-based and the size is 1–100. Queries of up to 250 characters match title, class, author, or reviewer across the school's history before paging. Search normalizes Persian and Arabic letter and digit variants and whitespace, including nonbreaking spaces. The response returns an `asOf` cutoff. The reviewer page sends it on subsequent page requests so new decisions appear when the reviewer opens a fresh history view or submits a new search. `GET /{reviewId}` returns the full snapshot. `GET ?history=true` retains the original list response for API clients.

## Page design

- Reviewers open «صف تأیید» from the academic sidebar or dashboard shortcut. School administrators and delegated reviewers use it repeatedly, on desktop and on phones. The web page belongs to `web/controller/`; the queue API belongs to `academic/controller/` and requires `ACADEMIC` and the reviewer permission. Authors continue from «تکالیف کلاسی» with `ACADEMIC` and `HOMEWORK_MANAGE`.
- The queue defaults to pending homework and offers a separate decision-history view. Cards present the assignment title, class, author, submission time, and deadline. The reviewer opens a card to read the instructions and notes before deciding. «تأیید و انتشار» is the primary action in the detail view. «درخواست اصلاح» and «رد درخواست» are secondary actions. Rejection asks for confirmation.
- Reuse `layout/main.jte`, the navbar, and the school-scope notice with Bulma cards, form controls, and status text. Keep the review on one screen and stack controls on narrow viewports so the note remains usable with the keyboard open. Wrap long titles and instructions. Search title, class, and author and paginate long lists. Format dates and digits with `window.Calendar`.
- Show loading before an empty state. Explain that submitted homework will appear in an empty queue. Announce success and failures, show note validation inline, and keep the note when a decision fails on a round that remains open. Allow returning to the list before saving. On a stale decision, reload the current queue state and ask the reviewer to read the current assignment before taking action.
- Fetch school-scoped queue and history data with `X-School-ID`; mutations also send the CSRF header. Reset the page and reload on school changes. Queue and teacher views follow the shared school and permission error handling.
- The existing settings page adds a checkbox under «تأیید تکالیف». It explains what happens when the requirement changes and shows its own saving state, confirmation, and error.

## Acceptance and verification

- A draft and every unpublished review state stay hidden from students. Approval makes the assignment visible only to current class members. An approval after the assignment deadline fails without publishing.
- A change request preserves the reason and allows a corrected submission to enter the queue. A rejection preserves the reason. A stale decision cannot decide a later resubmission. Retrying a successful decision does not duplicate its history record.
- A user without the review permission cannot read or decide the queue. A reviewer from another school cannot see, decide, or infer the presence of an assignment. Authors can only submit their own assignments in classes they teach.
- `HomeworkFlowIntegrationTest` exercises approval, revision, rejection, a passed deadline, authorization, tenant isolation, and existing homework publication against PostgreSQL. `SchoolSettingsFlowIntegrationTest`, `SchoolSettingsApiIntegrationTest`, `NavPermissionsFlowIntegrationTest`, and `ModularityTests` passed alongside it. Maven compiled all JTE templates.
- Regression tests cover an author losing the class or homework permission before approval, Persian search across pages, snapshot access by school and reviewer permission, and preserving the second occurrence of a deadline during the fall clock change.
- The follow-up Chrome check exercised authenticated history search, loading a decision snapshot, and restoring keyboard focus to the decision's row on return.
- Chrome verified the authenticated workflow at 375px and 1440px. The run enabled the setting, submitted a draft, requested changes, resubmitted, approved, and checked reviewer history and student visibility. A rendered reviewer-page check also covered loading, rejection, and retaining a note after a failed request.
