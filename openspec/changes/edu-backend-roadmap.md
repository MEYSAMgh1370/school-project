# Edu backend roadmap

Status: stages 1 and 2 implemented for homework. Stages 3 and 4 are implemented. Later stages are proposed. Product decisions are open unless recorded in a feature proposal or decision record.

## Start here in a new session

> Read `openspec/changes/edu-backend-roadmap.md`. Check the current implementation and help me design the first unfinished slice. Use my published edu project as the frontend reference.

1. Read [AGENTS.md](../../AGENTS.md), [the OpenSpec index](../project.md), and [current system behavior](../specs/current-system.md). Check the working tree, migrations, and relevant tests for features that may have landed since this roadmap was written.
2. Use the [published edu app](https://remix-school-project-9861.ai.studio/) for screen layouts, styles, and interactions. Use the [edu GitHub repository](https://github.com/MEYSAMgh1370/edu) for component source. If they differ, use the published screen for visual behavior and identify any product decision the difference raises. Use the school app's JTE, Bulma, and Alpine conventions to connect the design to real APIs.
3. Work on one slice at a time. Confirm unresolved decisions that change behavior, permissions, or the data model. Record the agreed contract and acceptance tests in a feature-specific OpenSpec proposal before implementation.
4. Verify the slice through real routes and role-specific flows. Update the feature proposal and current specification after verification, and link the completed slice from this roadmap so the next session can resume.

## Current baseline

The school app already has class enrollment, grades, exams, daily attendance and absence-excuse review, tuition and installments, study plans, calendar events, school and role switching, and Bale notifications. Reuse those contracts where the edu screen has equivalent behavior. The existing public school route is a named entry page, and the existing profile API reads account data and updates the phone number. [Current system](../specs/current-system.md) · [Initial edu workspace UI changes](https://github.com/MEYSAMgh1370/school-project/pull/168)

## Implementation order

| Stage | Feature | Scope and decisions |
| --- | --- | --- |
| 1 | Homework and submissions | Implemented. Direct publication, a text submission with revisions before the deadline or feedback, and written feedback. See [class homework](class-homework.md). |
| 2 | Approval queue | Implemented for homework with a school opt-in, delegated review, publication on approval, change requests, rejection, and decision history. See the [homework approval queue](homework-approval-queue.md). Extensions to exams, teaching materials, and announcements remain proposed. |
| 3 | Notification center and dashboard analytics | Implemented. See [notification center](notification-center.md) and [dashboard analytics](dashboard-analytics.md). Dashboard amounts depend on the [monetary unit](finance-monetary-unit.md) decision. |
| 4 | Announcements, stories, and public portal | Implemented. Role-scoped member announcements, 24-hour member stories, and an administrator-approved public profile on `/s/{slug}`. See [school communications](school-communications.md). |
| 5 | Disciplinary records and surveys | For discipline, decide staff access, corrections, guardian visibility, and notification policy. For surveys, decide audience, response limits, anonymity, aggregate-result visibility, and abuse reporting. Give the two workflows separate permissions and verification scenarios. |
| 6 | Class Plus | Start with support tickets and replies. Plan counseling appointments and notes, transport check-ins and guardian notifications, extra classes, and the teaching-material library as separate slices. Per-period attendance is explicitly undecided in edu and remains an open product decision. |
| 7 | Profile editing | Extend the existing account profile with display name and avatar. Keep email-change design separate because email participates in sign-in and password recovery. Decide how a new email is verified before it becomes active. |

Stages express the suggested delivery order. If publication requires approval from the first release, bring the minimum homework review and decision history from stage 2 into stage 1.

## Class homework

Implemented in the [class homework change](class-homework.md), which records the publication, eligibility, deadline, revision, and authorization rules.

**Target flow.** A teacher creates homework for one class. The assignment becomes visible to eligible students after the agreed publication step. A student submits work, the teacher returns feedback, and the student can see their own feedback. Use the published edu «تکالیف کلاسی» and «تکالیف درسی من» screens as the reference.

**Original design questions.** Can the teacher publish directly, or does an authorized reviewer have to approve it? Record which school or role policies apply. Then resolve the minimum related decisions for the slice:

- Which teachers can assign to a class, and how do enrollment changes affect assignment and submission access?
- Are deadlines required? Is late work or resubmission allowed, and when can students see feedback?
- Does the first slice need attachments? If so, agree on supported file types, limits, visibility, and retention. Inspect the existing expense attachment implementation for patterns.
- Does the first slice include a guardian view? If so, decide which linked guardians can view or submit work.
- Confirm ownership in `academic` or a new module after inspecting the existing class, enrollment, permission, and entitlement boundaries. Record that choice in the feature proposal.

**Original implementation sequence.**

1. Inspect [AcademicFacade](../../src/main/java/com/example/roshdeandishe/academic/AcademicFacade.java), [ClassController](../../src/main/java/com/example/roshdeandishe/academic/controller/ClassController.java), and [MyGradesController](../../src/main/java/com/example/roshdeandishe/academic/controller/MyGradesController.java) for class and self-service scoping. Check related tests and [the existing homework proposal](proposed-work.md#homework-feed-messaging-and-video).
2. Specify the assignment and submission states, permissions, tenant and class boundaries, and API contract. Add any required Flyway migration and ship the teacher and student flows through the normal web entry points.
3. Verify the full create-to-feedback flow with a PostgreSQL-backed integration test. Cover access from another school or class, submissions by the wrong student, and visibility before publication. Cover retries, deadlines, attachment access, and guardians where the agreed contract includes them. Run the relevant focused tests and `ModularityTests` if module boundaries change. Check the edu-derived screens in Chrome on desktop and mobile.

## Progress

| Slice | State | Proposal or implementation |
| --- | --- | --- |
| Class homework | Implemented | [Class homework and submissions](class-homework.md) |
| Approval queue for homework | Implemented | [Homework approval queue](homework-approval-queue.md) |
| Notification center | Implemented | [Notification center](notification-center.md) |
| Dashboard analytics | Implemented | [Dashboard analytics](dashboard-analytics.md) |
| Announcements, stories, and public portal | Implemented | [School communications](school-communications.md) |
| Later stages | Proposed | See the implementation order above |
