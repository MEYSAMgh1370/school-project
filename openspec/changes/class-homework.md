# Class homework and submissions

Status: implemented. Direct teacher publication confirmed on 2026-12-06.

The later [homework approval queue](homework-approval-queue.md) adds an opt-in review requirement. Direct publication remains the default.

## Before this change

The school app had classroom and enrollment records. The [edu backend roadmap](edu-backend-roadmap.md#class-homework) proposed the flow from assignment through submission to returned feedback. [`ClassController`](../../src/main/java/com/example/roshdeandishe/academic/controller/ClassController.java) establishes tenant-scoped class access. [`TimetableFacade`](../../src/main/java/com/example/roshdeandishe/academic/TimetableFacade.java) identifies classes taught by a class lead or timetable teacher. [`MyGradesController`](../../src/main/java/com/example/roshdeandishe/academic/controller/MyGradesController.java) checks active membership before resolving self-service data.

A saved copy of the edu frontend shows direct publication, a late-work toggle, text or file submissions, and a guardian homework link. The roadmap leaves those behaviors open for the first release.

## First release

- Use `academic` and its existing `ACADEMIC` entitlement. Add a homework management permission and require both that permission and a teaching assignment for the target class. `HOMEWORK_MANAGE` is granted to `TEACHER`. When a school has a current year, only that year's timetable entries establish teaching eligibility for current-year or unattributed classes. When the school has yet to select a current year, all years are eligible. Derive student identity from the signed-in account and active enrollment.
- Let the teacher who creates the homework publish it directly and return written feedback once per submission. Keep drafts visible to their author only. Repeating a successful publication or repeating an identical feedback request preserves the original timestamp.
- Use current class membership for student access. Students who join the class can see published assignments. Students who leave lose access, and their submitted work remains on the assignment for the teacher.
- Require a deadline and one text submission per student per assignment. Students may replace their text before the deadline until feedback is returned. The student can see their feedback as soon as the teacher returns it. File attachments and guardian access are deferred.

## Web flow

- Teachers open «تکالیف کلاسی» from the sidebar, select a class, then create an assignment. The assignment detail shows submissions and lets the author return feedback. The teacher form and each feedback form fit on one screen.
- Students open «تکالیف درسی من» from the sidebar and see published homework for their class. Each assignment shows its deadline and submission status. Its detail shows the instructions, the student's own answer form, and any returned feedback.
- Use the shared JTE layout and sidebar, Bulma cards and forms, and the locale calendar. Stack cards and controls on mobile. Show loading and empty states before and after fetching, keep form input on failure, and announce validation and success messages in Persian.
- Use school-scoped management routes with `X-School-ID`, and school-scoped `/api/me/**` routes for student data. Use CSRF on mutations and reload data after a school switch.

## API

- Teacher routes use `/api/admin/schools/{schoolId}/homework`. `GET /classes` lists eligible teaching classes. `GET /` lists the author's assignments and `POST /` creates a draft. `PUT /{assignmentId}/publication` publishes it.
- `GET /{assignmentId}/submissions` lists the responses and their revisions for the author. `PUT /{assignmentId}/submissions/{submissionId}/feedback` requires the `expectedRevision` the teacher reviewed. If the answer has changed, the request returns `409` and leaves the submission open for review. Returning to the submissions list refreshes the answers and keeps the teacher’s feedback draft for that submission in the current school session. The teacher reviews the latest answer and explicitly sends the feedback. Feedback can be returned after the deadline.
- Student routes use `/api/me/schools/{schoolId}/homework`. `GET /` lists published class assignments, each with the student's submission if present. `PUT /{assignmentId}/submission` creates or replaces that student's answer. Deadlines are stored and compared as instants. The web form uses the browser's time zone.
- An inaccessible assignment or submission returns `404`. A closed or returned submission rejects changes with `409`. The database keeps one submission per student per assignment.

## Verification

- Flyway migration `V36` creates assignments and submissions, with one submission per student and assignment and foreign keys that enforce school ownership.
- `HomeworkFlowIntegrationTest` verifies draft visibility, publication, submission, revision, deadline enforcement, feedback, and class transfers against PostgreSQL. It exercises denied access for other schools, unrelated teachers, ineligible students, peers, and guardians.
- `ModularityTests`, `TimetableFlowIntegrationTest`, `MyEnrollmentFlowIntegrationTest`, and `NavPermissionsFlowIntegrationTest` passed alongside the homework flows.
- Chrome verified the authenticated teacher and student workflow at 375px and 1440px against a local PostgreSQL database. The flow covered sidebar entry, hidden drafts, direct publication, submission and revision, and returned feedback.
