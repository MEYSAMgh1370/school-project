# Class Plus extra classes

Status: backend and web pages implemented.

Extra classes follow [transport check-ins and guardian notifications](class-plus-transport.md) in the [Edu backend roadmap](edu-backend-roadmap.md#implementation-order). The `academic` module already owns classes, student rosters, teacher assignments, and guardian links. Its weekly timetable supports extracurricular activity labels. The roadmap leaves the extra-class scheduling and enrollment workflow open.

## First release

- Staff with `EXTRA_CLASS_MANAGE` and the school `ACADEMIC` entitlement schedule a one-time session with a title, an existing class, an eligible teacher, and start and end instants. School administrators can delegate the permission through custom roles. Teacher eligibility uses the school's existing `TIMETABLE_ASSIGNABLE` permission.
- A session cannot overlap another active extra session for either its class or its teacher in the same school. Adjacent sessions are allowed. Staff can cancel a session, and eligible viewers can still see its canceled status in history. Repeating a cancellation keeps the original cancellation time.
- The assigned eligible teacher, active students currently in the class, and active guardians linked to those students can read the schedule. Read access follows current school roles, class assignments, and guardian links. Session responses contain class and teacher details without exposing a student roster.

## API

- `GET` and `POST /api/admin/schools/{schoolId}/extra-classes` list and schedule sessions. Creation accepts `title`, `classId`, `teacherUserId`, `startsAt`, and `endsAt`. `GET /{id}` reads a session and `PUT /{id}/cancellation` cancels it.
- `GET /api/me/schools/{schoolId}/extra-classes` and `GET /{id}` expose the caller's eligible sessions. A session outside the caller's scope returns `404`. Lists use zero-based pages of 20 and support `period=UPCOMING` by default or `period=HISTORY` for ended and canceled sessions.

## Web pages

- Staff use `/manage-extra-classes` to schedule an occasional one-time session and review cancellations. The education sidebar and administrator dashboard link to it using `EXTRA_CLASS_MANAGE`. The primary action «برنامه‌ریزی جلسه» opens a short inline form with title, class, teacher, and start and end fields. Canceling a session requires a single confirmation dialog that identifies the session and restores keyboard focus when closed.
- Assigned teachers, eligible students, and linked guardians use `/my-extra-classes` from the education sidebar to see time, title, class, teacher, and status. Eligible custom instructor roles see the link through `TIMETABLE_ASSIGNABLE`. Upcoming and history filters use the backend's pagination. Cards and names wrap at phone widths.
- Both pages show distinct loading, retry, denied, and empty states. Staff see inline and announced validation and keep their draft after a failed request. A wrong tap can be undone by closing the form or canceling the confirmation. Forms stay inline for the phone keyboard. Long lists use server pages and long names wrap.
- Shared JTE layout, navbar, and Bulma controls support Persian RTL and localized date entry. Dates and times display in the selected school's time zone. A repeated hour requires an explicit offset. `SchoolApi` supplies the selected school and CSRF token. A school switch clears private state and ignores older responses.
- The pages use the staff and self-service schedule endpoints above. List responses supply the school time zone. Staff load `GET /choices` on the staff prefix for class and eligible teacher IDs and labels with the same permission used to schedule. The API owns eligibility checks.

## Verification targets

- Staff can schedule a session and cancel it. The teacher and participants belong to the selected school.
- The assigned teacher, eligible students, and active guardians linked to those students can see the session.
- Users without permission and users in other schools cannot manage the session. Session reads reflect current class placement and guardian links.

The [PostgreSQL-backed HTTP flow](../../src/test/java/com/example/roshdeandishe/ExtraClassFlowIntegrationTest.java) checks delegated scheduling, concurrent conflicts, pagination, cancellation retries, and access revocation after class, role, and guardian-link changes.

The browser flow verifies staff scheduling and cancellation, the assigned teacher's schedule, the student's schedule, and the linked guardian's schedule and cancellation history. Chrome checks the Persian RTL layouts at 375px and 1440px.
