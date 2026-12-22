# Notification center

Status: implemented.

A member checks upcoming deadlines and marks items read in «اعلان‌ها», a daily, mobile-first page reached from the shared navbar bell. Active memberships in the selected school determine eligibility. The inbox runs independently of outbound Bale delivery.

- Exam closing reminders appear for a student's own available exams through seven calendar days ahead. Display and count those days in the same calendar as the exam page.
- Tuition reminders appear for the student or a linked guardian with the corresponding active role. Use unpaid dated installments when a plan exists, or the unpaid invoice deadline otherwise. Include the next seven days and overdue items until paid. Show the deadline and whether it is overdue.
- Calendar events use existing reminder roles and lead times. Event links open a detail view inside the inbox with the event title, date, and school. The view rechecks the event reminder window and recipient roles, independently of the selected academic year. Expired events and exams leave the feed.
- An explicit «علامت‌گذاری به‌عنوان خوانده‌شده» action saves read state per school, user, source, and deadline occurrence. Rescheduling creates a new occurrence. Concurrent writes are idempotent. Reads and writes recheck eligibility.
- If an item is no longer eligible when marked read, reload the current inbox page and its unread count.

The existing notification module owns the self-service API and Flyway read receipts. GET /api/me/schools/{schoolId}/notifications returns a bounded page and the full unread count. GET with an event reminder key returns that eligible event. PUT on /notifications/{key}/read records a read. The authenticated user and path school determine scope. Each domain retains ownership of its data. The web page uses shared JTE, Bulma, Alpine and locale-aware dates and digits. The bell and list reset on school change, and the inbox names the selected school in its header. The page covers loading, empty, filled, error/retry and read confirmation states.
