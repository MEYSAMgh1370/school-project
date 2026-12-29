# Class Plus support tickets and replies

Status: backend and web pages implemented as the first slice of [stage 6](edu-backend-roadmap.md#implementation-order).

The first slice is a private conversation between a school member and authorized support staff at that school. The `school` module owns the conversation under `SCHOOL_COMMUNICATIONS`. School administrators receive `SUPPORT_TICKET_MANAGE` and can delegate it through custom roles.

## Workflow

- Any active member of an active school can open a ticket with a subject and an initial text message. The requester can list and read their own tickets and reply while the ticket is open.
- Authorized support staff see the school's queue, read the conversation, and reply. Requester access depends on active membership in the ticket's school. Staff access depends on `SUPPORT_TICKET_MANAGE` in that school.
- Support staff can close a ticket. Both parties can continue reading its history. Closure ends replies, and the requester can open a new ticket if the issue returns. Each reply keeps its author type and timestamp. A ticket and its first message are saved together. Reply and closure requests serialize on the ticket row.
- Use separate school-scoped routes under `/api/me/schools/{schoolId}/support-tickets` and `/api/admin/schools/{schoolId}/support-tickets`. Both provide paginated reads. Access to another requester's or another school's ticket must return the same response as an unknown ticket.

## API

- Member routes provide `POST /` with `subject` and `body`, and `GET /` for the requester's tickets. Staff use `GET /` for the school queue and `PUT /{ticketId}/closure` to close a ticket. Repeating closure preserves its timestamp. Both lists accept optional `status=OPEN|CLOSED` and a zero-based `page`, ordered by latest activity first.
- Both route families provide `GET /{ticketId}` for the ticket, `GET /{ticketId}/replies?page=` for messages including the opening message in newest-first order, and `POST /{ticketId}/replies` with `body`. Creation and reply return `201`. The server derives the author and school from the authenticated request. Replies expose `authorType` (`REQUESTER` or `SUPPORT`), body, and creation time. Staff ticket summaries also include the requester's display name.
- Subject and body are plain text, with limits of 160 and 4,000 characters. Blank or oversized values return `400`. Inaccessible and unknown tickets return `404`, and replies to a closed ticket return `409`. Lists return up to 20 items with `hasNext`.

## Acceptance

- A requester opens a ticket and sends a reply. Delegated support staff can read it in their queue and answer. The requester sees the replies in the same conversation.
- Verify requester isolation, cross-school isolation on both route families, loss of active membership, and the independent staff permission.
- Verify idempotent closure, read access after closure, and that rejected replies leave the history unchanged.

## Web pages

Members use `/support-tickets` to ask the selected school for help and follow their own conversations, often on a phone. Staff use `/manage-support-tickets` to review the school's queue and resolve requests during an office session. Both links live under «مدرسه» in `NavCatalog`. The member link covers all active school roles. The staff link and dashboard shortcut follow `SUPPORT_TICKET_MANAGE`, including delegated roles. The REST APIs remain the access boundary.

The shared JTE and Bulma layout moves from a paginated, status-filtered list to a single conversation. The member list's primary action is «ایجاد درخواست». In an open conversation it is «ارسال پاسخ». Staff close through a confirmation dialog with a cancel action, and closed conversations show the retained history. A search field filters the current ticket page. Reply pages display messages chronologically within each page, with controls to reach older messages.

Cards and forms stack at phone width. The inline composer stays usable with the keyboard open, long text wraps, and canceled actions return focus to their trigger. Loading, empty, access, validation, and success states use the shared notices and labeled controls. Failed writes preserve input. Requests use `SchoolApi` with the selected school and CSRF on writes, while self-service authorization uses the school in the API path. School changes discard the previous school's drafts, data, and in-flight results.

## Verification

[Migration V48](../../src/main/resources/db/migration/V48__school_support_tickets.sql) applied on PostgreSQL 18. The [HTTP flow tests](../../src/test/java/com/example/roshdeandishe/SupportTicketFlowIntegrationTest.java) passed for a teacher and delegated support staff, tenant and requester isolation, revocation and suspension, invalid input, and competing reply and closure requests. `ModularityTests` passed in the same run.

The same HTTP flow verifies authenticated page rendering and login redirects. Chrome exercised creation, replies in both directions, keyboard cancellation of closure, closed history, and denied staff access at 375px and 1440px. JavaScript regression tests cover delayed responses during a school switch and preserving reply text after a failed send.
