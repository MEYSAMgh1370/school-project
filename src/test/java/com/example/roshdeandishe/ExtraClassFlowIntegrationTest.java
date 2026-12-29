package com.example.roshdeandishe;

import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.IamFacade.ModuleCode;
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
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ExtraClassFlowIntegrationTest {

    private static final String TITLE = "جلسهٔ تمرین ریاضی";
    private static final String CLASS_NAME = "پنجم الف";
    private static final String TEACHER_NAME = "معلم جلسه";

    @Autowired private MockMvc mvc;
    @Autowired private IamFacade iam;
    @Autowired private JdbcTemplate jdbc;

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void schedulesForCurrentClassAndLimitsVisibilityToTeacherStudentsAndLinkedGuardians() throws Exception {
        School school = createSchool();
        long classId = createClass(school, CLASS_NAME);
        long otherClass = createClass(school, "پنجم ب");
        Student student = enroll(school, classId);
        Student otherStudent = enroll(school, otherClass);
        User guardian = member(school, "سرپرست دانش‌آموز", "PARENT");
        User unlinkedGuardian = member(school, "سرپرست بدون پیوند", "PARENT");
        linkGuardian(school, student, guardian);

        iam.createCustomRole(school.id(), "EXTRA_CLASS_INSTRUCTOR", "مدرس انتخابی", List.of("TIMETABLE_ASSIGNABLE"));
        User teacher = member(school, TEACHER_NAME, "PARENT");
        long teachingMembership = iam.createMembership(teacher.id(), school.id(), "EXTRA_CLASS_INSTRUCTOR");
        User unassignedTeacher = member(school, "معلم دیگر", "TEACHER");
        iam.createCustomRole(school.id(), "EXTRA_CLASS_COORDINATOR", "هماهنگ‌کننده", List.of("EXTRA_CLASS_MANAGE"));
        User coordinator = member(school, "هماهنگ‌کنندهٔ کلاس", "EXTRA_CLASS_COORDINATOR");

        call(coordinator, null, get("/manage-extra-classes"), null).andExpect(status().isOk())
                .andExpect(view().name("extra-classes")).andExpect(model().attribute("mode", "staff"));
        call(teacher, null, get("/my-extra-classes"), null).andExpect(status().isOk())
                .andExpect(view().name("extra-classes")).andExpect(model().attribute("mode", "mine"));
        String choices = school.adminSessions() + "/choices";
        call(coordinator, school.id(), get(choices), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.classes", hasSize(2)))
                .andExpect(jsonPath("$.teachers[?(@.id == " + teacher.id().value() + ")].name", hasSize(1)))
                .andExpect(jsonPath("$.teachers[?(@.id == " + guardian.id().value() + ")]").isEmpty())
                .andExpect(jsonPath("$.teachers[0].email").doesNotExist());
        call(guardian, school.id(), get(choices), null).andExpect(status().isForbidden());

        Instant start = futureStart();
        Instant end = start.plus(45, ChronoUnit.MINUTES);
        Map<String, Object> body = booking(classId, teacher, start, end);
        call(unassignedTeacher, school.id(), post(school.adminSessions()), body).andExpect(status().isForbidden());
        JsonNode created = json(call(coordinator, school.id(), post(school.adminSessions()), body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.classId").value(classId))
                .andExpect(jsonPath("$.className").value(CLASS_NAME))
                .andExpect(jsonPath("$.teacherUserId").value(teacher.id().value()))
                .andExpect(jsonPath("$.teacherName").value(TEACHER_NAME))
                .andExpect(jsonPath("$.title").value(TITLE)));
        long id = created.path("id").asLong();
        assertThat(Instant.parse(created.path("startsAt").asText())).isEqualTo(start);
        assertThat(Instant.parse(created.path("endsAt").asText())).isEqualTo(end);
        staff(school, get(school.adminSessions() + "/" + id), null).andExpect(status().isOk());
        staff(school, get(school.adminSessions()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(id));

        for (User viewer : List.of(teacher, student.user(), guardian)) {
            call(viewer, null, get(school.mySessions()), null).andExpect(status().isOk())
                    .andExpect(jsonPath("$.timeZone").value("Asia/Tehran"))
                    .andExpect(jsonPath("$.items", hasSize(1))).andExpect(jsonPath("$.items[0].id").value(id));
            JsonNode session = json(call(viewer, null, get(school.mySessions() + "/" + id), null)
                    .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id)));
            assertThat(session.has("students") || session.has("roster") || session.has("participants")).isFalse();
            assertThat(session.toString()).doesNotContain(student.user().email());
        }
        for (User viewer : List.of(unassignedTeacher, otherStudent.user(), unlinkedGuardian)) {
            assertNotVisible(school, viewer, id);
        }

        jdbc.update("""
                delete from academic.student_guardians
                where school_id = ? and student_id = ? and guardian_user_id = ?
                """, school.id(), student.id(), guardian.id().value());
        assertNotVisible(school, guardian, id);
        linkGuardian(school, student, guardian);
        jdbc.update("update academic.students set class_id = ? where school_id = ? and id = ?",
                otherClass, school.id(), student.id());
        assertNotVisible(school, student.user(), id);
        assertNotVisible(school, guardian, id);

        iam.setMembershipActive(school.id(), teachingMembership, false);
        assertNotVisible(school, teacher, id);
    }

    @Test
    void validatesTenantTeacherAndTimeAndRetainsCanceledSessionsInHistory() throws Exception {
        School home = createSchool();
        School other = createSchool();
        long firstClass = createClass(home, CLASS_NAME);
        long nextClass = createClass(home, "پنجم ب");
        long foreignClass = createClass(other, CLASS_NAME);
        User teacher = member(home, TEACHER_NAME, "TEACHER");
        User secondTeacher = member(home, "معلم دوم", "TEACHER");
        User foreignTeacher = member(other, "معلم مدرسهٔ دیگر", "TEACHER");
        Instant start = futureStart();
        Instant end = start.plus(45, ChronoUnit.MINUTES);

        staff(home, post(home.adminSessions()), booking(foreignClass, teacher, start, end))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.type", endsWith("/extra-class-not-found")));
        staff(home, post(home.adminSessions()), booking(firstClass, foreignTeacher, start, end))
                .andExpect(status().isBadRequest());
        staff(home, post(home.adminSessions()), booking(firstClass, teacher, end, start))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.type", endsWith("/invalid-extra-class")));
        call(other.admin(), other.id(), post(home.adminSessions()), booking(firstClass, teacher, start, end))
                .andExpect(status().isBadRequest());

        long id = createSession(home, firstClass, teacher, start, end);
        String session = home.adminSessions() + "/" + id;
        staff(other, get(other.adminSessions() + "/" + id), null).andExpect(status().isNotFound());
        staff(other, put(other.adminSessions() + "/" + id + "/cancellation"), null).andExpect(status().isNotFound());
        call(other.admin(), null, get(other.mySessions() + "/" + id), null).andExpect(status().isNotFound());
        staff(home, post(home.adminSessions()), booking(firstClass, secondTeacher, start, end))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.type", endsWith("/extra-class-overlap")));
        staff(home, post(home.adminSessions()), booking(nextClass, teacher, start, end))
                .andExpect(status().isConflict());
        long adjacent = createSession(home, firstClass, teacher, end, end.plus(45, ChronoUnit.MINUTES));

        call(teacher, home.id(), put(session + "/cancellation"), null).andExpect(status().isForbidden());
        String canceledAt = json(staff(home, put(session + "/cancellation"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.canceledAt").isString())).path("canceledAt").asText();
        staff(home, put(session + "/cancellation"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.canceledAt").value(canceledAt));
        call(teacher, null, get(home.mySessions()), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1))).andExpect(jsonPath("$.items[0].id").value(adjacent));
        call(teacher, null, get(home.mySessions()).param("period", "HISTORY"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1))).andExpect(jsonPath("$.items[0].id").value(id));
        call(teacher, null, get(home.mySessions() + "/" + id), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.canceledAt").value(canceledAt));
        createSession(home, firstClass, teacher, start, end);
        iam.setSchoolEntitlement(home.id(), new ModuleCode("ACADEMIC"), false);
        staff(home, get(home.adminSessions()), null).andExpect(status().isForbidden());
        call(teacher, null, get(home.mySessions()), null).andExpect(status().isForbidden());
    }

    @Test
    void concurrentSessionsForOneTeacherCannotBothBeScheduledAndListsPaginateByTime() throws Exception {
        School school = createSchool();
        long firstClass = createClass(school, CLASS_NAME);
        long secondClass = createClass(school, "پنجم ب");
        User teacher = member(school, TEACHER_NAME, "TEACHER");
        Instant start = futureStart();
        Instant end = start.plus(45, ChronoUnit.MINUTES);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch begin = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> concurrentBooking(school, booking(firstClass, teacher, start, end), ready, begin));
            var second = executor.submit(() -> concurrentBooking(school, booking(secondClass, teacher, start, end), ready, begin));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            begin.countDown();
            assertThat(List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(201, 409);
        }
        staff(school, get(school.adminSessions()), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)));

        List<Long> later = jdbc.queryForList("""
                with sessions as (
                    insert into academic.extra_classes (school_id, class_id, teacher_user_id, title, starts_at, ends_at)
                    select ?, ?, ?, ?, cast(? as timestamptz) + n * interval '1 day',
                           cast(? as timestamptz) + n * interval '1 day'
                    from generate_series(1, 20) as n
                    returning id, starts_at
                )
                select id from sessions order by starts_at
                """, Long.class, school.id(), firstClass, teacher.id().value(), TITLE,
                start.atOffset(ZoneOffset.UTC), end.atOffset(ZoneOffset.UTC));
        staff(school, get(school.adminSessions()), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(20)))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.items[19].id").value(later.get(18)));
        call(teacher, null, get(school.mySessions()).param("page", "1"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.items[0].id").value(later.getLast()));
    }

    private int concurrentBooking(School school, Map<String, Object> body, CountDownLatch ready, CountDownLatch begin)
            throws Exception {
        ready.countDown();
        if (!begin.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Concurrent bookings did not start");
        }
        return staff(school, post(school.adminSessions()), body).andReturn().getResponse().getStatus();
    }

    private void assertNotVisible(School school, User user, long sessionId) throws Exception {
        call(user, null, get(school.mySessions()), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));
        call(user, null, get(school.mySessions() + "/" + sessionId), null).andExpect(status().isNotFound());
    }

    private long createSession(School school, long classId, User teacher, Instant start, Instant end) throws Exception {
        return json(staff(school, post(school.adminSessions()), booking(classId, teacher, start, end))
                .andExpect(status().isCreated())).path("id").asLong();
    }

    private static Map<String, Object> booking(long classId, User teacher, Instant start, Instant end) {
        return Map.of("title", TITLE, "classId", classId, "teacherUserId", teacher.id().value(),
                "startsAt", start.toString(), "endsAt", end.toString());
    }

    private static Instant futureStart() {
        return Instant.now().plus(14, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MINUTES);
    }

    private School createSchool() throws Exception {
        User admin = register("مدیر مدرسه");
        long id = json(call(admin, null, post("/api/admin/schools"), Map.of(
                "name", "مدرسهٔ کلاس فوق‌برنامه " + UUID.randomUUID(), "timezone", "Asia/Tehran", "locale", "fa-IR",
                "level", "ELEMENTARY")).andExpect(status().isOk())).path("id").asLong();
        return new School(id, admin);
    }

    private long createClass(School school, String name) throws Exception {
        return json(staff(school, post(school.adminPath() + "/classes"), Map.of("name", name, "gradeLevel", 5))
                .andExpect(status().isOk())).path("id").asLong();
    }

    private Student enroll(School school, long classId) throws Exception {
        User user = register("دانش‌آموز");
        long id = json(staff(school, post(school.adminPath() + "/students"),
                Map.of("email", user.email(), "fullName", "دانش‌آموز", "classId", classId))
                .andExpect(status().isOk())).path("studentId").asLong();
        return new Student(id, user);
    }

    private User member(School school, String name, String role) throws Exception {
        User user = register(name);
        iam.createMembership(user.id(), school.id(), role);
        return user;
    }

    private void linkGuardian(School school, Student student, User guardian) throws Exception {
        staff(school, post(school.adminPath() + "/students/" + student.id() + "/guardians"),
                Map.of("guardianUserId", guardian.id().value())).andExpect(status().isOk());
    }

    private User register(String name) throws Exception {
        String email = "extra-class-" + UUID.randomUUID() + "@example.test";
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

    private record School(long id, User admin) {
        String adminPath() {
            return "/api/admin/schools/" + id;
        }

        String adminSessions() {
            return adminPath() + "/extra-classes";
        }

        String mySessions() {
            return "/api/me/schools/" + id + "/extra-classes";
        }
    }
}
