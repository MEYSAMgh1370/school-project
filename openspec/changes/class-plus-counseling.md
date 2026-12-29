# Class Plus counseling appointments and notes

Status: backend and web pages implemented and verified as the next [Class Plus slice](edu-backend-roadmap.md#implementation-order).

The school app has student records, guardian links, and school-scoped permissions. Neither the working tree nor the edu source defines a counseling appointment or note workflow. `academic` is the proposed owner because it already scopes student and guardian records to a school.

## First release

- Give authorized staff a dedicated scheduling permission. Staff schedule, reschedule, and cancel an appointment for one student and one eligible counselor in the same school. Store start and end as instants, and reject overlapping active appointments in that school for either participant, including concurrent bookings.
- An active student or linked guardian can read only the appointments for their permitted students. The assigned counselor can read their schedule. Keep scheduling responses limited to appointment metadata.
- Only the assigned counselor with `COUNSELING_NOTES_MANAGE` can read and append private, timestamped notes for an appointment. Scheduling uses `COUNSELING_SCHEDULE_MANAGE`, granted to school administrators and delegable. Notes permission is explicitly delegated through school roles. The student and counselor are fixed at booking. Cancellation preserves note history and ends new note entry.
- Use the current school, student, and guardian checks on every request. Keep notes on separate routes and out of appointment lists and notifications. Use plain text and paginate the appointment and note lists.

## API

- Staff use `GET` and `POST /api/admin/schools/{schoolId}/counseling-appointments`, `GET /{id}` to reload a booking, and `PUT /{id}/schedule` and `PUT /{id}/cancellation` to change it. Booking accepts `studentId`, `counselorUserId`, `startsAt`, and `endsAt`. Both writes to an existing appointment require `expectedRevision`. Rescheduling also accepts the two timestamps. Repeating a successful cancellation is idempotent. Overlap, stale changes, and rescheduling a canceled appointment return `409`. Adjacent appointments are allowed.
- `GET /api/me/schools/{schoolId}/counseling-appointments` lists the caller's permitted student or counselor schedule. Counselors can list their assignments at `GET /api/admin/schools/{schoolId}/counseling-notes` and read or append notes at `GET` and `POST /{appointmentId}` with `body` on writes. Permission and identity checks precede note access, including after cancellation. Inaccessible appointment IDs return `404` to callers with the notes permission. Schedule lists use `period=UPCOMING` by default and `period=HISTORY` for past and canceled appointments. Lists use zero-based `page` and up to 20 items.

## Acceptance

- Verify booking, rescheduling, cancellation, and concurrent attempts to book overlapping appointments.
- Verify student and guardian access to the permitted schedule, including revocation when the relevant role or link is removed. Verify same-school peer and cross-school isolation.
- Verify that scheduling permissions and family access cannot disclose a note. Verify the approved counselor access policy, permission revocation, and the separation of scheduling and note responses.

## Web pages

The «آموزش» sidebar links to `/manage-counseling` for scheduling staff, `/my-counseling` for students and guardians, and `/counseling-notes` for counselors with the delegated notes permission. Staff get a dashboard shortcut. Staff book by student and counselor name, then review times and status before rescheduling or confirming cancellation. Families see the time and participants first on a phone. Counselors select one of their assignments and then read or append its notes. The primary actions are «رزرو جلسه» for staff and «ثبت یادداشت» inside the counselor's selected assignment.

The academic API supplies named staff booking choices, display names for participants in already-authorized appointment responses, and an assigned-only schedule on the notes prefix. The page controller and shared JTE layout live in `web`. The API controls access. Requests go through `SchoolApi` with the selected school and CSRF on writes. Switching schools or losing access clears private data and ignores outstanding responses.

Paginated cards wrap on narrow screens. The booking and note forms stay in the document flow so users can type with the phone keyboard open. Date input follows the locale and the form labels times in the device time zone before sending ISO instants. Canceling a form or confirmation returns focus. Failed submissions preserve inputs and report validation beside the relevant field and in the shared notice. Loading, empty, denied-access, and success states remain distinct.

## Schedule usability and change protection

The existing pages keep their sidebar and role boundaries. The appointment lists open on upcoming and in-progress appointments, nearest start first, with a separate history view for past and canceled appointments. Both views use server pagination. Booking choices and the fixed participant labels in the reschedule form distinguish duplicate names with their record IDs. Rescheduling preserves the exact stored instants for untouched fields. When a local hour is repeated, staff choose the UTC offset before saving a changed time.

Rescheduling and cancellation require the appointment revision shown to staff. A stale submission returns a conflict, keeps the current schedule intact, and prompts staff to reload and review current details. The same stacked cards and inline forms apply on mobile. Validation preserves drafts, and the cancellation dialog still closes with Escape.

## Verification

[Migration V49](../../src/main/resources/db/migration/V49__counseling_appointments_and_notes.sql) applied on PostgreSQL 18. The [counseling HTTP flows](../../src/test/java/com/example/roshdeandishe/CounselingFlowIntegrationTest.java) cover concurrent bookings, rescheduling, cancellation, note privacy, and revoked access. Modularity, role management, and disciplinary record flows passed in the same run.

The page and navigation tests verify authentication, booking-choice scope, and counselor-only schedules. Chrome exercised booking, rescheduling, family schedule visibility, counselor note entry, denied access, and keyboard cancellation at 375px and 1440px. JavaScript tests cover stale school responses, preserving drafts after failed submissions, and invalid dates.

[Migration V50](../../src/main/resources/db/migration/V50__counseling_appointment_revision.sql) initializes existing appointments at revision 1. Integration tests cover stale changes, cancellation retries, and pagination in all three schedule views. JavaScript tests cover duplicate booking names and repeated local times. Chrome verified duplicate choices, stale recovery, rescheduling, history, private notes, and cancellation at phone and desktop widths.
