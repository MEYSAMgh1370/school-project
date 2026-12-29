# Disciplinary records and surveys

Status: backend and web pages implemented on 2026-12-23 as stage 5 of the [edu backend roadmap](edu-backend-roadmap.md), with Flyway migrations `V46` and `V47`.

The current school app tracks attendance and absence excuses. Those records do not model disciplinary incidents. School posts already provide tenant-scoped staff publishing and active-role audiences, which can inform survey audience checks. The two workflows need separate permissions so that survey management never grants access to student records.

Stage 5 includes the school-scoped REST APIs, database records, and authenticated web pages for both workflows.

## Disciplinary records

`academic` owns this workflow under the `ACADEMIC` entitlement. `DISCIPLINE_MANAGE` is granted to school administrators and available for delegation through custom roles. Authorized staff can create and finalize records for students in their school, and correct records with a reason. Each revision preserves the record's prior content and records its actor and timestamp in the same transaction. The student is fixed at creation. Updates require the revision the staff member reviewed.

The student and currently linked guardians can read finalized records. Their active school membership must include `STUDENT` or `PARENT`, respectively. Family responses omit internal revision history and actor details. Finalization and correction send no automatic alerts.

- Under `/api/admin/schools/{schoolId}/disciplinary-records`, `GET /` lists records, optionally filtered by `studentId`. `POST /` creates a draft with `studentId`, `incidentDate`, `title`, and `details`. `PUT /{recordId}/finalization` takes `expectedRevision`. `PUT /{recordId}/correction` takes the reviewed revision, updated incident fields, and `reason`. `GET /{recordId}/revisions` lists the full revision snapshots. Stale writes return `409`.
- `GET /api/me/schools/{schoolId}/disciplinary-records` lists finalized records for the caller's own student record and linked children, with an optional `studentId` filter. The lists return up to 20 items per request. `beforeId` pages through records, and `beforeRevision` pages through a record's revision history.

Verify creation, finalization, correction history, and a stale correction attempt. A staff account with only survey permissions and a staff account in another school must be denied. Verify that drafts, other students' records, and records for a guardian whose link or active role was removed are excluded.

## Surveys

`school` owns surveys under the `SCHOOL_COMMUNICATIONS` entitlement. `SURVEY_MANAGE` is granted to school administrators and available for delegation through custom roles. Managers publish a single-choice survey to selected school roles, including custom roles, and can close it. An eligible account can cast one anonymous ballot across all its roles. Participation and choice counts are updated separately in one transaction so that a duplicate submission cannot count twice and there is no voter-to-choice record.

Managers can see aggregate totals while voting is open and after closure. Eligible members can see their own participation status and report a survey for managers to review. Reports are separate from ballots. Only an active membership in a selected role gives member access, including when an account holds additional roles or loses the role after publication.

- Under `/api/admin/schools/{schoolId}/surveys`, `GET /audiences` lists selectable roles and `POST /` publishes a question with its options and role codes. `GET /` and `GET /{surveyId}` read surveys. `PUT /{surveyId}/closure` closes voting. `GET /{surveyId}/results` and `GET /{surveyId}/reports` are manager-only reads.
- Under `/api/me/schools/{schoolId}/surveys`, `GET /` lists eligible surveys with participation status. `POST /{surveyId}/vote` accepts an option ID in the request body. `POST /{surveyId}/reports` accepts a reason. A repeated vote or report, or a vote after closure, returns `409`.

Verify publication to a custom role, a newly ineligible account, two concurrent responses from the same account, responses after closure, permitted result visibility, and reporting. Test both directions of the permission boundary and check that routes in one school cannot read or change another school's surveys. Neither results nor reports may associate a voter with a choice.

## Web pages

The authenticated pages use the shared JTE layout and school selector. Staff reach discipline from «آموزش» and survey management from «مدرسه», with dashboard shortcuts for administrators and delegated managers. Students and guardians reach finalized records from «آموزش». All school roles, including custom roles, can open the survey feed from «مدرسه». The selected role controls navigation display. The APIs enforce access against active memberships and the requested school.

| Page | User goal and layout |
| --- | --- |
| `/disciplinary-records` | Staff find the student and recent records first, then see draft/finalized status and available record actions. The header action «ایجاد پیش‌نویس» opens an in-page form. Finalization asks for confirmation before family visibility changes. Corrections show the reviewed revision and require a reason. Revision history stays beside the selected record. |
| `/my-disciplinary-records` | Students and guardians check finalized records on their phones. A student filter appears when useful, followed by the incident date, title, and details in stacked cards. |
| `/manage-surveys` | Managers review survey status and select a survey to see its audience, aggregate totals, and reports. The header action «ساخت نظرسنجی» opens an in-page form for the question, answer options, and audience. Publishing and closing have explicit actions, with confirmation before closing. |
| `/surveys` | Members open a survey on their phones, choose one answer, and review the choice before «ثبت پاسخ». The card shows open, answered, or closed status. «گزارش نظرسنجی» opens a reason field separately from the vote. |

Discipline pages request the named student choices from `GET …/disciplinary-records/students`. Staff receive only IDs and names from the permitted school's roster. The family endpoint supplies those fields for the students whose records the caller can already read. Staff audit responses include the actor's display name when available. The remaining calls use the existing records and survey endpoints above. Requests send the selected school ID and the CSRF token on mutations. A school change clears forms, selections, and prior data, and responses from previous selections are discarded.

Occasional staff work uses a search field and stacked cards that fit at 375px. Lists expose the API's cursors or pages to continue past the first 20 items. Controls wrap, and forms stay in the document flow above the phone keyboard. The shared notices announce loading, empty states, actionable access errors, validation, and successful changes. Dates and numbers use the active locale, labels associate errors with their inputs, and long Persian text wraps inside cards. A rejected write preserves input. If a discipline revision is stale, staff must open the current record before resubmitting. Canceling a form or confirmation returns to the list or selected record.

## Verification

The [disciplinary record flow](../../src/test/java/com/example/roshdeandishe/DisciplinaryRecordsFlowIntegrationTest.java) and [survey flow](../../src/test/java/com/example/roshdeandishe/SurveyFlowIntegrationTest.java) passed against PostgreSQL 18 with Flyway running all migrations through `V47`. The same run passed the modularity, role management, school communications, and homework tests.

The web flows verify all four login-protected page routes, management for delegated roles, family student names, and navigation visibility. JavaScript tests cover delayed school changes, stale corrections, and concurrent vote submissions from the same page.

Chrome verified the Persian RTL layouts at 375px and 1440px using the live APIs. Staff drafted, finalized, corrected, and reviewed a disciplinary record. A student and linked guardian saw the finalized record. A manager published a role-targeted survey, and an eligible student voted and reported it. The manager viewed totals and reports and closed voting. The browser check exercised loading, empty, validation, and denied-access states.
