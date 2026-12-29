# Class Plus transport check-ins and guardian notifications

Status: staff APIs, staff web pages, and guardian inbox integration implemented.

This is the next slice in the [Edu backend roadmap](edu-backend-roadmap.md#implementation-order). IAM already seeds the school-scoped `TRANSPORTATION` entitlement. Academic owns student and guardian links. Notification owns the in-app inbox and outbound Bale delivery.

## First release

- School administrators and delegated staff with `TRANSPORT_CHECK_IN_MANAGE` can record school-wide check-ins when `TRANSPORTATION` is enabled. Reuse the existing school entitlement and academic student lookup.
- Each student and school-local trip date has one boarding entry and one drop-off entry. Staff can record either event. The event timestamp must fall on the trip date in the school time zone and cannot be in the future.
- Each correction appends a revision with the staff actor, recorded time, and reason. A correction can replace the timestamp or void an erroneous entry. Replays do not create a second revision. A stale revision returns a conflict.
- The existing notification center shows the latest check-in or correction to active, linked guardians only. It includes the student and trip date. A correction replaces the earlier inbox entry and starts unread. The inbox includes revisions recorded in the last seven days plus today in the school time zone. Alerts are in-app only.

## Staff API

- Base path `/api/admin/schools/{schoolId}/transport-check-ins`. `GET ?tripDate=YYYY-MM-DD&page=0` lists the latest check-ins for a school date, 20 per page.
- `GET` and `PUT /students/{studentId}/trips/{tripDate}/{kind}` read or record a check-in. `kind` is `BOARDING` or `DROP_OFF`. A write takes `occurredAt` as an ISO instant.
- `GET .../history` lists the audit revisions. `PUT .../correction` accepts `expectedRevision`, `reason`, and an ISO `occurredAt`. Send a null `occurredAt` to void the entry.

## Guardian inbox

Transport items are served by the existing notification list, detail, and mark-read APIs and displayed at `/notifications`. The item key is `TRANSPORT-{revisionId}`. A superseded key returns `404` for detail and mark-read. Audit reasons and staff identifiers stay on the staff API.

## Staff web pages

- Staff open «سرویس مدرسه» from the education sidebar or administrator dashboard shortcut. The mobile-first `/manage-transport` page puts the school-local trip date first, then the day's paginated records and «ثبت رویداد». The inline form supports repeated entry with a searchable student selector, check-in type, and time. Duplicate student names show record IDs.
- Each record links to `/manage-transport/check-in` for the current status, timestamp, and audited history. The detail link carries the originating school and the check-in key. Changing schools returns to the new school's list. «اصلاح ثبت» opens the inline correction form. Voiding a record requires confirmation. History shows revision, actor ID, recording time, and reason. Correcting a void can restore the check-in.
- Use the shared layout, navbar, page header, and Bulma boxes and notices. Cards and names wrap at narrow widths. Keep forms in the document flow above the mobile keyboard, with labeled inputs and inline and announced validation. Student names can be searched across the roster and the day list uses 20 records per API page. A wrong tap can be undone by canceling the draft. Failed submissions preserve input, and stale corrections require reviewing the latest revision before saving.
- Show distinct loading, empty, denied, retry, and success states. Date and time labels use the display locale and the school's time zone. The API receives ISO dates and instants. A time that occurs twice requires a UTC offset choice. `SchoolApi` sends the selected school and CSRF token, and a school switch discards private state and ignores in-flight responses.
- `web` owns both pages. Both use the transport day list, record, history, and correction APIs, plus a `GET /choices` endpoint on the same prefix. The choices endpoint supplies only roster identifiers and display names, and the school time zone. All calls use `TRANSPORTATION` and `TRANSPORT_CHECK_IN_MANAGE` for access.

## Verification targets

- Staff can record both check-in types within their school. A retry does not create a duplicate check-in or alert. Corrections retain the original entry and who made the change.
- A staff member without permission or a caller from another school cannot record or retrieve the check-in.
- A transport alert is available after its check-in commits. Unlinked guardians and guardians without an active school membership cannot read alerts or mark them read. Guardian-link revocation takes effect on subsequent inbox requests.

[The PostgreSQL-backed transport flow](../../src/test/java/com/example/roshdeandishe/TransportCheckInFlowIntegrationTest.java) covers concurrent retries, tenant and permission checks, audit history, correction and void alerts, receipt eligibility, and revocation.

The same flow verifies both staff page routes and the choices endpoint for a delegated transport role. The JavaScript regressions cover school-local clock conversion, stale corrections, duplicate records, and school changes.
