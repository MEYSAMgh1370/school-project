# Edu backend roadmap

Status: proposed, updated 2026-11-30. The first implementation slice is class homework. Product decisions are open unless recorded in a feature proposal or decision record.

## Start here in a new session

> Read `openspec/changes/edu-backend-roadmap.md`. Check the current implementation and help me design the first unfinished slice. Start with homework and confirm who can publish an assignment before implementing the workflow. Use my published edu project as the frontend reference.

1. Read [AGENTS.md](../../AGENTS.md), [the OpenSpec index](../project.md), and [current system behavior](../specs/current-system.md). Check the working tree, migrations, and relevant tests for features that may have landed since this roadmap was written.
2. Use the [published edu app](https://remix-school-project-9861.ai.studio/) for screen layouts, styles, and interactions. Use the [edu GitHub repository](https://github.com/MEYSAMgh1370/edu) for component source. If they differ, use the published screen for visual behavior and identify any product decision the difference raises. Use the school app's JTE, Bulma, and Alpine conventions to connect the design to real APIs.
3. Work on one slice at a time. Confirm unresolved decisions that change behavior, permissions, or the data model. Record the agreed contract and acceptance tests in a feature-specific OpenSpec proposal before implementation.
4. Verify the slice through real routes and role-specific flows. Update the feature proposal and current specification after verification, and link the completed slice from this roadmap so the next session can resume.

## Current baseline

The school app already has class enrollment, grades, exams, daily attendance and absence-excuse review, tuition and installments, study plans, calendar events, school and role switching, and Bale notifications. Reuse those contracts where the edu screen has equivalent behavior. The existing public school route is a named entry page, and the existing profile API reads account data and updates the phone number. [Current system](../specs/current-system.md) · [Initial edu workspace UI changes](https://github.com/MEYSAMgh1370/school-project/pull/168)

## Implementation order

| Stage | Feature | Scope and decisions |
| --- | --- | --- |
| 1 | Homework and submissions | One class assignment from teacher to student submission to returned feedback. Decide publication, class eligibility, due dates, retries or resubmission, guardian visibility, and attachment policy. |
| 2 | Approval queue | Use the homework workflow to establish submission for review, approval, change requests, rejection, and decision history. Confirm who can review, whether authors can approve their own work, and which schools or roles require approval. Extend to exams, teaching materials, and announcements after each publication contract is agreed. |
| 3 | Notification center and dashboard analytics | Start from existing exam deadlines, tuition dues, and calendar events. Define unread state, recipient scope, and deduplication. Use existing attendance and grade data for charts, with agreed date ranges, denominators, and behavior for unrecorded data. Reuse the current tuition percentage and settle the [monetary unit](finance-monetary-unit.md) before adding dashboard amounts. |
| 4 | Announcements, stories, and public portal | Extend the existing `/s/{slug}` entry route with approved school-managed public information. Add audience-scoped announcements, then expiring stories. Decide publication permissions, audience, retention, viewer-list access, and whether external sharing is in scope before exposing content publicly. |
| 5 | Disciplinary records and surveys | For discipline, decide staff access, corrections, guardian visibility, and notification policy. For surveys, decide audience, response limits, anonymity, aggregate-result visibility, and abuse reporting. Give the two workflows separate permissions and verification scenarios. |
| 6 | Class Plus | Start with support tickets and replies. Plan counseling appointments and notes, transport check-ins and guardian notifications, extra classes, and the teaching-material library as separate slices. Per-period attendance is explicitly undecided in edu and remains an open product decision. |
| 7 | Profile editing | Extend the existing account profile with display name and avatar. Keep email-change design separate because email participates in sign-in and password recovery. Decide how a new email is verified before it becomes active. |

Stages express the suggested delivery order. If publication requires approval from the first release, bring the minimum homework review and decision history from stage 2 into stage 1.

## First slice: homework

**Target flow.** A teacher creates homework for one class. The assignment becomes visible to eligible students after the agreed publication step. A student submits work, the teacher returns feedback, and the student can see their own feedback. Use the published edu «تکالیف کلاسی» and «تکالیف درسی من» screens as the reference.

**Decide first.** Can the teacher publish directly, or does an authorized reviewer have to approve it? Record which school or role policies apply. Then resolve the minimum related decisions for the slice:

- Which teachers can assign to a class, and how do enrollment changes affect assignment and submission access?
- Are deadlines required? Is late work or resubmission allowed, and when can students see feedback?
- Does the first slice need attachments? If so, agree on supported file types, limits, visibility, and retention. Inspect the existing expense attachment implementation for patterns.
- Does the first slice include a guardian view? If so, decide which linked guardians can view or submit work.
- Confirm ownership in `academic` or a new module after inspecting the existing class, enrollment, permission, and entitlement boundaries. Record that choice in the feature proposal.

**Implementation sequence.**

1. Inspect [AcademicFacade](../../src/main/java/com/example/roshdeandishe/academic/AcademicFacade.java), [ClassController](../../src/main/java/com/example/roshdeandishe/academic/controller/ClassController.java), and [MyGradesController](../../src/main/java/com/example/roshdeandishe/academic/controller/MyGradesController.java) for class and self-service scoping. Check related tests and [the existing homework proposal](proposed-work.md#homework-feed-messaging-and-video).
2. Specify the assignment and submission states, permissions, tenant and class boundaries, and API contract. Add any required Flyway migration and ship the teacher and student flows through the normal web entry points.
3. Verify the full create-to-feedback flow with a PostgreSQL-backed integration test. Cover access from another school or class, submissions by the wrong student, and visibility before publication. Cover retries, deadlines, attachment access, and guardians where the agreed contract includes them. Run the relevant focused tests and `ModularityTests` if module boundaries change. Check the edu-derived screens in Chrome on desktop and mobile.

## Progress

| Slice | State | Proposal or implementation |
| --- | --- | --- |
| Class homework | Proposed. Publication policy is the first open decision. | Feature-specific proposal pending |
| Approval queue and later stages | Proposed | Add a link here when a feature proposal is recorded |
