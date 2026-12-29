package com.example.roshdeandishe;

import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.IamFacade.UserId;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CounselingFlowIntegrationTest {

    private static final String COUNSELOR_ROLE = "TEST_COUNSELOR";
    private static final String NOTE_BODY = "متن آزمایشی یادداشت محرمانه";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private IamFacade iam;

    @Autowired
    private JdbcTemplate jdbc;

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void scheduleRejectsEitherParticipantOverlapAndAllowsAdjacentAppointments() throws Exception {
        School school = createSchool();
        long classId = createClass(school);
        Student student = enroll(school, classId);
        Student otherStudent = enroll(school, classId);
        addCounselorRole(school);
        User counselor = counselor(school);
        User otherCounselor = counselor(school);
        Instant start = futureStart();
        Instant end = start.plus(30, ChronoUnit.MINUTES);

        long id = book(school, student, counselor, start, end);
        String appointment = school.appointments() + "/" + id;
        staff(school, get(appointment), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(1));

        staff(school, post(school.appointments()), booking(student, otherCounselor, start, end))
                .andExpect(status().isConflict());
        staff(school, post(school.appointments()), booking(otherStudent, counselor, start, end))
                .andExpect(status().isConflict());
        staff(school, post(school.appointments()), booking(otherStudent, otherCounselor, end, start))
                .andExpect(status().isBadRequest());
        book(school, student, counselor, end, end.plus(30, ChronoUnit.MINUTES));

        staff(school, put(appointment + "/schedule"), timeRange(end, end.plus(30, ChronoUnit.MINUTES), 1))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type", endsWith("/counseling-appointment-overlap")));

        Instant newStart = start.plus(2, ChronoUnit.HOURS);
        Instant newEnd = newStart.plus(30, ChronoUnit.MINUTES);
        staff(school, put(appointment + "/schedule"), Map.of("startsAt", newStart.toString(), "endsAt", newEnd.toString()))
                .andExpect(status().isBadRequest());
        staff(school, put(appointment + "/cancellation"), Map.of()).andExpect(status().isBadRequest());
        JsonNode rescheduled = json(staff(school, put(appointment + "/schedule"), timeRange(newStart, newEnd, 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(2))
                .andExpect(jsonPath("$.studentId").value(student.id()))
                .andExpect(jsonPath("$.counselorUserId").value(counselor.id().value())));
        assertThat(Instant.parse(rescheduled.path("startsAt").asText())).isEqualTo(newStart);
        assertThat(Instant.parse(rescheduled.path("endsAt").asText())).isEqualTo(newEnd);

        assertStale(staff(school, put(appointment + "/schedule"), timeRange(start, end, 1)));
        assertStale(staff(school, put(appointment + "/cancellation"), Map.of("expectedRevision", 1)));
        JsonNode current = json(staff(school, get(appointment), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2)));
        assertThat(Instant.parse(current.path("startsAt").asText())).isEqualTo(newStart);
        assertThat(Instant.parse(current.path("endsAt").asText())).isEqualTo(newEnd);
        assertThat(current.path("canceledAt").isNull()).isTrue();

        JsonNode canceled = json(staff(school, put(appointment + "/cancellation"), Map.of("expectedRevision", 2))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(3))
                .andExpect(jsonPath("$.canceledAt").isString()));
        for (int revision : List.of(2, 3)) {
            staff(school, put(appointment + "/cancellation"), Map.of("expectedRevision", revision))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(3))
                    .andExpect(jsonPath("$.canceledAt").value(canceled.path("canceledAt").asText()));
        }
        assertStale(staff(school, put(appointment + "/cancellation"), Map.of("expectedRevision", 1)));
        staff(school, put(appointment + "/schedule"), timeRange(start, end, 3))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type", endsWith("/counseling-appointment-canceled")));
        book(school, student, counselor, newStart, newEnd);
    }

    @Test
    void everySchedulePaginatesUpcomingAndHistoryInEachPeriodOrder() throws Exception {
        School school = createSchool();
        Student student = enroll(school, createClass(school));
        addCounselorRole(school);
        User counselor = counselor(school);
        Instant future = futureStart();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MINUTES);
        long futureId = book(school, student, counselor, future, future.plus(1, ChronoUnit.HOURS));
        long ongoing = book(school, student, counselor, now.minus(1, ChronoUnit.HOURS), now.plus(1, ChronoUnit.HOURS));
        long ended = book(school, student, counselor, now.minus(3, ChronoUnit.HOURS), now.minus(2, ChronoUnit.HOURS));
        Instant canceledStart = future.plus(1, ChronoUnit.DAYS);
        long firstCanceled = bookAndCancel(school, student, counselor, canceledStart);
        long secondCanceled = bookAndCancel(school, student, counselor, canceledStart);
        List<Long> later = jdbc.queryForList("""
                with later as (
                    insert into academic.counseling_appointments
                        (school_id, student_id, counselor_user_id, starts_at, ends_at)
                    select ?, ?, ?, cast(? as timestamptz) + n * interval '1 day',
                           cast(? as timestamptz) + n * interval '1 day' + interval '1 hour'
                    from generate_series(2, 21) as n
                    returning id, starts_at
                )
                select id from later order by starts_at
                """, Long.class, school.id(), student.id(), counselor.id().value(),
                future.atOffset(ZoneOffset.UTC), future.atOffset(ZoneOffset.UTC));

        List<ScheduleViewer> schedules = List.of(
                new ScheduleViewer(school.admin(), school.id(), school.appointments()),
                new ScheduleViewer(student.user(), null, school.myAppointments()),
                new ScheduleViewer(counselor, school.id(), school.adminApi() + "/counseling-notes"));
        for (ScheduleViewer viewer : schedules) {
            call(viewer.user(), viewer.tenant(), get(viewer.path()), null)
                    .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(20)))
                    .andExpect(jsonPath("$.page").value(0)).andExpect(jsonPath("$.hasNext").value(true))
                    .andExpect(jsonPath("$.items[0].id").value(ongoing))
                    .andExpect(jsonPath("$.items[1].id").value(futureId))
                    .andExpect(jsonPath("$.items[19].id").value(later.get(17)));
            call(viewer.user(), viewer.tenant(), get(viewer.path()).param("period", "UPCOMING").param("page", "1"), null)
                    .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(2)))
                    .andExpect(jsonPath("$.page").value(1)).andExpect(jsonPath("$.hasNext").value(false))
                    .andExpect(jsonPath("$.items[0].id").value(later.get(18)))
                    .andExpect(jsonPath("$.items[1].id").value(later.get(19)));
            call(viewer.user(), viewer.tenant(), get(viewer.path()).param("period", "HISTORY"), null)
                    .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(3)))
                    .andExpect(jsonPath("$.hasNext").value(false))
                    .andExpect(jsonPath("$.items[0].id").value(secondCanceled))
                    .andExpect(jsonPath("$.items[1].id").value(firstCanceled))
                    .andExpect(jsonPath("$.items[2].id").value(ended));
            call(viewer.user(), viewer.tenant(), get(viewer.path()).param("period", "HISTORY").param("page", "1"), null)
                    .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)))
                    .andExpect(jsonPath("$.page").value(1)).andExpect(jsonPath("$.hasNext").value(false));
        }
    }

    @Test
    void concurrentBookingsForOneCounselorPersistExactlyOneAppointment() throws Exception {
        School school = createSchool();
        long classId = createClass(school);
        Student firstStudent = enroll(school, classId);
        Student secondStudent = enroll(school, classId);
        addCounselorRole(school);
        User counselor = counselor(school);
        Instant start = futureStart();
        Instant end = start.plus(30, ChronoUnit.MINUTES);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch startRequests = new CountDownLatch(1);

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> concurrentBooking(school, firstStudent, counselor, start, end,
                    ready, startRequests));
            var second = executor.submit(() -> concurrentBooking(school, secondStudent, counselor, start, end,
                    ready, startRequests));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            startRequests.countDown();
            assertThat(List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(201, 409);
        }

        staff(school, get(school.appointments()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(1)));
    }

    @Test
    void onlyTheAssignedCounselorCanAccessNotesAndFamilySeesOnlyItsSchedule() throws Exception {
        School school = createSchool();
        School otherSchool = createSchool();
        long classId = createClass(school);
        Student student = enroll(school, classId);
        Student peer = enroll(school, classId);
        Student foreign = enroll(otherSchool, createClass(otherSchool));
        User guardian = register("سرپرست");
        long guardianMembership = iam.createMembership(guardian.id(), school.id(), "PARENT");
        iam.createMembership(guardian.id(), school.id(), "TEACHER");
        linkGuardian(school, student, guardian);
        addCounselorRole(school);
        addCounselorRole(otherSchool);
        User assigned = register("مشاور مسئول");
        long counselorMembership = iam.createMembership(assigned.id(), school.id(), COUNSELOR_ROLE);
        iam.createMembership(assigned.id(), school.id(), "TEACHER");
        for (String path : List.of("/manage-counseling", "/my-counseling", "/counseling-notes")) {
            mvc.perform(get(path)).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/login"));
        }
        staff(school, get("/manage-counseling"), null).andExpect(status().isOk());
        call(student.user(), null, get("/my-counseling"), null).andExpect(status().isOk());
        call(assigned, null, get("/counseling-notes"), null).andExpect(status().isOk());
        iam.createMembership(assigned.id(), otherSchool.id(), COUNSELOR_ROLE);
        User unassigned = counselor(school);
        iam.createMembership(unassigned.id(), school.id(), "PARENT");
        linkGuardian(school, student, unassigned);
        counselor(otherSchool);
        User suspended = counselor(school);
        jdbc.update("update iam.users set status = 'SUSPENDED' where id = ?", suspended.id().value());
        User inactive = register("مشاور غیرفعال");
        long inactiveMembership = iam.createMembership(inactive.id(), school.id(), COUNSELOR_ROLE);
        iam.setMembershipActive(school.id(), inactiveMembership, false);
        Instant start = futureStart();
        Instant end = start.plus(30, ChronoUnit.MINUTES);

        String choices = school.appointments() + "/choices";
        staff(school, get(choices), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.students[*].id", containsInAnyOrder((int) student.id(), (int) peer.id())))
                .andExpect(jsonPath("$.students[0].name").value("دانش‌آموز"))
                .andExpect(jsonPath("$.students[0].email").doesNotExist())
                .andExpect(jsonPath("$.counselors[*].id", containsInAnyOrder(assigned.id().value().intValue(),
                        unassigned.id().value().intValue())))
                .andExpect(jsonPath("$.counselors[0].name").isString())
                .andExpect(jsonPath("$.counselors[0].email").doesNotExist());
        call(assigned, school.id(), get(choices), null).andExpect(status().isForbidden());
        call(otherSchool.admin(), otherSchool.id(), get(choices), null).andExpect(status().isBadRequest());

        staff(school, post(school.appointments()), booking(foreign, assigned, start, end))
                .andExpect(status().isNotFound());
        long id = book(school, student, assigned, start, end);
        String notes = school.notes(id);
        String assignedSchedule = school.adminApi() + "/counseling-notes";

        call(assigned, school.id(), post(notes), Map.of("body", NOTE_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.body").value(NOTE_BODY))
                .andExpect(jsonPath("$.createdAt").isString());
        call(assigned, school.id(), get(notes), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].body").value(NOTE_BODY));

        staff(school, get(notes), null).andExpect(status().isForbidden());
        staff(school, post(notes), Map.of("body", "یادداشت مدیر")).andExpect(status().isForbidden());
        call(assigned, school.id(), get(school.appointments()), null).andExpect(status().isForbidden());
        call(student.user(), school.id(), get(notes), null).andExpect(status().isForbidden());
        call(guardian, school.id(), get(notes), null).andExpect(status().isForbidden());
        call(unassigned, school.id(), get(notes), null).andExpect(status().isNotFound());
        call(unassigned, school.id(), post(notes), Map.of("body", "یادداشت مشاور دیگر"))
                .andExpect(status().isNotFound());
        call(assigned, otherSchool.id(), get(otherSchool.notes(id)), null).andExpect(status().isNotFound());
        call(assigned, otherSchool.id(), get(notes), null).andExpect(status().isBadRequest());

        assertScheduleWithoutNotes(staff(school, get(school.appointments()), null), id);
        String appointment = school.appointments() + "/" + id;
        staff(school, get(appointment), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id)).andExpect(jsonPath("$.notes").doesNotExist());
        staff(otherSchool, get(otherSchool.appointments() + "/" + id), null).andExpect(status().isNotFound());
        call(assigned, school.id(), get(appointment), null).andExpect(status().isForbidden());
        assertScheduleWithoutNotes(call(assigned, school.id(), get(assignedSchedule), null), id);
        staff(school, get(assignedSchedule), null).andExpect(status().isForbidden());
        call(unassigned, school.id(), get(assignedSchedule), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
        call(assigned, otherSchool.id(), get(otherSchool.adminApi() + "/counseling-notes"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
        for (User viewer : List.of(student.user(), guardian, assigned, unassigned)) {
            assertScheduleWithoutNotes(call(viewer, null, get(school.myAppointments()), null), id);
        }
        call(peer.user(), null, get(school.myAppointments()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
        call(assigned, null, get(otherSchool.myAppointments()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));

        jdbc.update("delete from academic.student_guardians where school_id = ? and student_id = ? and guardian_user_id = ?",
                school.id(), student.id(), guardian.id().value());
        call(guardian, null, get(school.myAppointments()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
        linkGuardian(school, student, guardian);
        iam.setMembershipActive(school.id(), guardianMembership, false);
        assertScheduleUnavailable(call(guardian, null, get(school.myAppointments()), null));

        staff(school, put(appointment + "/cancellation"), Map.of("expectedRevision", 1)).andExpect(status().isOk());
        call(assigned, school.id(), get(notes), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].body").value(NOTE_BODY));
        call(assigned, school.id(), post(notes), Map.of("body", "یادداشت دیگر پس از لغو"))
                .andExpect(status().isConflict());

        iam.setMembershipActive(school.id(), counselorMembership, false);
        call(assigned, school.id(), get(assignedSchedule), null).andExpect(status().isForbidden());
        call(assigned, school.id(), get(notes), null).andExpect(status().isForbidden());
        call(assigned, school.id(), post(notes), Map.of("body", "یادداشت پس از لغو دسترسی"))
                .andExpect(status().isForbidden());
    }

    private int concurrentBooking(School school, Student student, User counselor, Instant start, Instant end,
                                  CountDownLatch ready, CountDownLatch startRequests) throws Exception {
        ready.countDown();
        if (!startRequests.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Concurrent bookings did not start");
        }
        return staff(school, post(school.appointments()), booking(student, counselor, start, end))
                .andReturn().getResponse().getStatus();
    }

    private static Instant futureStart() {
        return Instant.now().plus(Duration.ofDays(14)).truncatedTo(ChronoUnit.MINUTES);
    }

    private long book(School school, Student student, User counselor, Instant start, Instant end) throws Exception {
        return json(staff(school, post(school.appointments()), booking(student, counselor, start, end))
                .andExpect(status().isCreated())).path("id").asLong();
    }

    private long bookAndCancel(School school, Student student, User counselor, Instant start) throws Exception {
        long id = book(school, student, counselor, start, start.plus(1, ChronoUnit.HOURS));
        staff(school, put(school.appointments() + "/" + id + "/cancellation"), Map.of("expectedRevision", 1))
                .andExpect(status().isOk());
        return id;
    }

    private static Map<String, ?> booking(Student student, User counselor, Instant start, Instant end) {
        return Map.of("studentId", student.id(), "counselorUserId", counselor.id().value(),
                "startsAt", start.toString(), "endsAt", end.toString());
    }

    private static Map<String, Object> timeRange(Instant start, Instant end, long revision) {
        return Map.of("startsAt", start.toString(), "endsAt", end.toString(), "expectedRevision", revision);
    }

    private static void assertStale(ResultActions result) throws Exception {
        result.andExpect(status().isConflict())
                .andExpect(jsonPath("$.type", endsWith("/counseling-appointment-stale")));
    }

    private static void assertScheduleWithoutNotes(ResultActions result, long id) throws Exception {
        String payload = result.andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value(id))
                .andExpect(jsonPath("$.items[0].studentName").value("دانش‌آموز"))
                .andExpect(jsonPath("$.items[0].counselorName").value("مشاور مسئول"))
                .andExpect(jsonPath("$.items[0].notes").doesNotExist())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(payload).doesNotContain(NOTE_BODY);
    }

    private static void assertScheduleUnavailable(ResultActions result) throws Exception {
        int status = result.andReturn().getResponse().getStatus();
        if (status == 200) {
            result.andExpect(jsonPath("$.items", hasSize(0)));
        } else {
            assertThat(status).isIn(403, 404);
        }
    }

    private void addCounselorRole(School school) {
        iam.createCustomRole(school.id(), COUNSELOR_ROLE, "مشاور", List.of("COUNSELING_NOTES_MANAGE"));
    }

    private User counselor(School school) throws Exception {
        User counselor = register("مشاور");
        iam.createMembership(counselor.id(), school.id(), COUNSELOR_ROLE);
        return counselor;
    }

    private School createSchool() throws Exception {
        User admin = register("مدیر مدرسه");
        long id = json(call(admin, null, post("/api/admin/schools"), Map.of(
                "name", "مدرسهٔ مشاوره " + UUID.randomUUID(), "timezone", "Asia/Tehran", "locale", "fa-IR",
                "level", "ELEMENTARY")).andExpect(status().isOk())).path("id").asLong();
        return new School(id, admin);
    }

    private long createClass(School school) throws Exception {
        return json(staff(school, post(school.adminApi() + "/classes"), Map.of("name", "پنجم الف", "gradeLevel", 5))
                .andExpect(status().isOk())).path("id").asLong();
    }

    private Student enroll(School school, long classId) throws Exception {
        User user = register("دانش‌آموز");
        long id = json(staff(school, post(school.adminApi() + "/students"),
                Map.of("email", user.email(), "fullName", "دانش‌آموز", "classId", classId))
                .andExpect(status().isOk())).path("studentId").asLong();
        return new Student(id, user);
    }

    private void linkGuardian(School school, Student student, User guardian) throws Exception {
        staff(school, post(school.adminApi() + "/students/" + student.id() + "/guardians"),
                Map.of("guardianUserId", guardian.id().value())).andExpect(status().isOk());
    }

    private User register(String name) throws Exception {
        String email = "counseling-" + UUID.randomUUID() + "@example.test";
        String password = "password123";
        call(null, null, post("/api/auth/register"), Map.of("email", email, "password", password, "fullName", name))
                .andExpect(status().isOk());
        MockHttpSession session = (MockHttpSession) call(null, null, post("/api/auth/login"),
                Map.of("email", email, "password", password))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
        assertThat(session).isNotNull();
        long id = json(mvc.perform(get("/api/me").session(session)).andExpect(status().isOk())).path("userId").asLong();
        return new User(new UserId(id), email, session);
    }

    private ResultActions staff(School school, MockHttpServletRequestBuilder request, Object body) throws Exception {
        return call(school.admin(), school.id(), request, body);
    }

    private ResultActions call(User user, Long schoolId, MockHttpServletRequestBuilder request, Object body)
            throws Exception {
        if (user != null) {
            request.session(user.session());
        }
        if (schoolId != null) {
            request.header("X-School-ID", schoolId);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));
        }
        return mvc.perform(request.with(csrf()));
    }

    private JsonNode json(ResultActions result) throws Exception {
        return mapper.readTree(result.andReturn().getResponse().getContentAsByteArray());
    }

    private record User(UserId id, String email, MockHttpSession session) {}

    private record Student(long id, User user) {}

    private record ScheduleViewer(User user, Long tenant, String path) {}

    private record School(long id, User admin) {
        String adminApi() {
            return "/api/admin/schools/" + id;
        }

        String appointments() {
            return adminApi() + "/counseling-appointments";
        }

        String myAppointments() {
            return "/api/me/schools/" + id + "/counseling-appointments";
        }

        String notes(long appointmentId) {
            return adminApi() + "/counseling-notes/" + appointmentId;
        }
    }
}
