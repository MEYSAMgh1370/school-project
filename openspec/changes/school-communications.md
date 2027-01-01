# Announcements, stories, and public portal

Status: implemented for stage 4 of the [edu backend roadmap](edu-backend-roadmap.md) in migrations `V43`–`V45`.

Before this change, the [school entry page](../../src/main/java/com/example/roshdeandishe/web/controller/SchoolEntryPageController.java) showed an active school's name and sign-in links. The [notification inbox](notification-center.md) shows reminders derived from existing school records. Schools need a way to publish their own messages to members and approve information for visitors.

## Publishing contract

- The member feed includes the story author's display name on authorized story rows. Names are resolved in one batch after the school, recipient, withdrawal and expiry filters. The feed does not return the author's user ID or email. This does not change public portal visibility.

- The publisher reuses the request ID when retrying a message with unchanged content and recipient roles, regardless of selection order. The publish API accepts an optional 32-character lowercase hexadecimal `requestId`, scoped to school and author. A retry returns the original active post or a `school-post-not-found` 404 after withdrawal or expiry. On that 404, the publisher keeps the form and uses a fresh request ID only if the user presses Publish again.
- The browser uses the feed's `serverTime` and elapsed time to check story expiry. A recheck preserves the earliest server time established by a valid clock sample. Returning to the story feed immediately removes stories already known to have expired and refreshes the feed. A gap greater than one second in either direction between the browser's wall and monotonic clocks triggers a fresh server read, including when a device suspends during a request. A transient recheck failure keeps stories whose expiry can still be verified and offers a retry.
- Access loss on a read or write clears the affected feed, publisher controls, or portal draft from the page. A rejected CSRF token returns 403 with `X-CSRF-Rejected: true`. The editor keeps unsaved input and lets the user retry with the browser's current token.

- The school module owns the feed and portal profile. The `SCHOOL_COMMUNICATIONS` module is available to every active school. `SCHOOL_POST_MANAGE` is granted to school admins and can be delegated through existing custom roles. Publishers can see posts across their school to manage them. School membership and permission checks always use the requested school and the signed-in user's active roles.
- Publishers explicitly choose everyone or one or more roles available for school membership in IAM. The picker includes all custom roles in that school. All active roles count for eligibility. Membership changes affect the next read. Posts publish immediately. Announcements are text. Stories support text or video. Announcements are retained until withdrawn. Stories leave the member and publisher feeds after 24 hours and are removed by the hourly cleanup. No story viewer identities are collected. External sharing is outside this slice.
- The public portal has a separate draft and approved snapshot. An active school admin edits, explicitly approves and publishes, or withdraws the snapshot. The portal permission is reserved for school admins and unavailable in custom-role assignment. Saving a draft leaves the approved snapshot in place. Approval checks the revision shown in the form. Public fields are a school introduction and optional address, public phone, and office hours. A school's slug and active status remain required for public visibility. The public route reads only the approved profile and the existing school name and sign-in entry. No class roster, staff identities, or member feed is exposed there.

## Pages and API

- Members check news on a phone at `/school-feed`. The school name and newest messages are first. Select «اطلاعیه‌ها» or «استوری‌ها», then open a post from its card. The signed-in feed calls `GET /api/me/schools/{schoolId}/school-posts`, scoped to the path and authenticated membership.
- Staff publish at `/school-posts` from the «مدرسه» sidebar group. Use «انتشار» in a compact form above the newest-first list. Show the audience explicitly before publishing and confirm withdrawal. Staff use `GET|POST /api/admin/schools/{schoolId}/school-posts`, `GET …/school-posts/audiences`, and `DELETE …/school-posts/{postId}`. The member and staff lists support a text search and bounded, 20-item pages per post type.
- School admins use `/school-portal` from «مدرسه». The page shows draft and published status, then the public information form and a link to the live page when a slug exists. Saving a draft is secondary to «انتشار اطلاعات». The publish action approves the saved revision displayed in the form, with an explicit public visibility confirmation. Admin requests use `GET|PUT /api/admin/schools/{schoolId}/public-portal` and `POST|DELETE …/public-portal/publication`.
- At `/s/{slug}`, visitors see the school name, primary «ورود» action, and approved information. Signed-in users retain the dashboard action. The [edu source](https://github.com/MEYSAMgh1370/edu/blob/main/src/views/SchoolPublicView.tsx) informs the school header and contact layout. Contact information comes from the approved form; class cards in the prototype require a separate public-data decision.

The authenticated pages use the shared layout and navbar. Use the selected school on every request, CSRF on mutations, and clear old-school content and form state when the school changes. Show loading before empty, keep input after recoverable failures, and place field errors beside labeled inputs and in the page notice. Use stacked cards, wrapping text, focusable controls, and locale-aware timestamps. The search and pagination handle long lists, forms stay in the document flow above the phone keyboard, and withdrawal requires confirmation.

## Acceptance

- A publisher can send a role-scoped message, and an eligible member sees it in the selected school. Unrelated roles, inactive members, and other schools receive no content. Invalid role choices fail without publishing. A withdrawn post and an expired story vanish from the feed.
- Drafts and member content are absent from anonymous HTML. The approved snapshot renders as escaped text, later draft edits stay private, withdrawal hides the snapshot, and suspended schools still return 404. A staff publisher cannot publish a public snapshot. Old approval requests cannot publish a newer revision.
- Verify the real API and page routes with PostgreSQL-backed flow tests, review module boundaries, and check the Persian layout at phone and desktop widths.

## Video extension (implemented in V53)

Members on phones open a story from the existing list, see its title, playback progress and optional caption, then move between stories in the current page or close the full-screen dialog. Text stays readable until navigation. Video plays inline with native controls and advances on completion. Keep the existing loading and empty states, offer retry for media errors, and close on access loss, expiry or school change.

Occasional publishers use the existing «انتشار» form and audience picker. Keep JSON text posts. For a story, allow a previewable MP4 within the existing 6 MiB multipart limit, with optional title and caption. Use multipart POST at the same admin route (JSON post and video parts), and GET /{postId}/video under each feed with the same school header and access rules. Keep CSRF, retry, field errors and navigation unchanged. Store bytes separately in school with cascading removal and no public URL.

The dashboard adds a horizontal row below the greeting for the newest member stories, linking to the full feed. Reuse the same viewer and refresh lifecycle. The linked edu main DashboardView.tsx has no story component, so use the existing dashboard styling.
