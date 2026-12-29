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
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TransportCheckInFlowIntegrationTest {
    private static final ZoneId SCHOOL_ZONE = ZoneId.of("Asia/Tehran");
    private static final ModuleCode TRANSPORT = new ModuleCode("TRANSPORTATION");
    private static final String STAFF_ROLE = "TRANSPORT_STAFF";
    private static final String CORRECTION_REASON = "اصلاح زمان ثبت‌شده";

    @Autowired private MockMvc mvc;
    @Autowired private IamFacade iam;
    @Autowired private JdbcTemplate jdbc;
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void staffRecordAndCorrectCheckInsAndOnlyEligibleGuardiansSeeCurrentAlerts() throws Exception {
        School school = createSchool();
        long student = enroll(school);
        LocalDate day = LocalDate.now(SCHOOL_ZONE).minusDays(1);
        Instant boardingTime = day.atStartOfDay(SCHOOL_ZONE).plusMinutes(20).toInstant();
        Instant dropOffTime = day.atTime(8, 0).atZone(SCHOOL_ZONE).toInstant();
        String boarding = school.checkIn(student, day, "BOARDING");
        String dropOff = school.checkIn(student, day, "DROP_OFF");
        Map<String, String> boardingBody = Map.of("occurredAt", boardingTime.toString());

        mvc.perform(get("/manage-transport")).andExpect(redirectedUrl("/login"));
        String choices = school.transport() + "/choices";
        call(school.admin(), school.id(), get(choices), null).andExpect(status().isForbidden());
        call(school.admin(), school.id(), put(boarding), boardingBody).andExpect(status().isForbidden());
        iam.setSchoolEntitlement(school.id(), TRANSPORT, true);
        User guardian = register("سرپرست دانش‌آموز");
        long parentMembership = iam.createMembership(guardian.id(), school.id(), "PARENT");
        iam.createMembership(guardian.id(), school.id(), "TEACHER");
        linkGuardian(school, student, guardian);
        User unrelated = register("سرپرست دیگر");
        iam.createMembership(unrelated.id(), school.id(), "PARENT");
        User staff = register("مسئول سرویس");
        iam.createCustomRole(school.id(), STAFF_ROLE, "کارمند سرویس", List.of("TRANSPORT_CHECK_IN_MANAGE"));
        iam.createMembership(staff.id(), school.id(), STAFF_ROLE);

        call(staff, null, get("/manage-transport"), null).andExpect(status().isOk())
                .andExpect(view().name("transport-check-ins")).andExpect(model().attribute("mode", "list"));
        call(staff, null, get("/manage-transport/check-in"), null).andExpect(status().isOk())
                .andExpect(view().name("transport-check-ins")).andExpect(model().attribute("mode", "detail"));
        call(staff, school.id(), get(choices), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.timeZone").value(SCHOOL_ZONE.getId()))
                .andExpect(jsonPath("$.students", hasSize(1)))
                .andExpect(jsonPath("$.students[0].id").value(student))
                .andExpect(jsonPath("$.students[0].name").value("دانش‌آموز سرویس"))
                .andExpect(jsonPath("$.students[0].email").doesNotExist());
        call(guardian, school.id(), get(choices), null).andExpect(status().isForbidden());

        call(guardian, school.id(), put(boarding), boardingBody).andExpect(status().isForbidden());
        call(staff, school.id(), put(boarding), Map.of("occurredAt", boardingTime.minusSeconds(3600).toString()))
                .andExpect(status().isBadRequest());
        try (var requests = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = requests.submit(() -> record(staff, school, boarding, boardingBody));
            var retry = requests.submit(() -> record(staff, school, boarding, boardingBody));
            assertThat(first.get(30, TimeUnit.SECONDS)).isEqualTo(retry.get(30, TimeUnit.SECONDS));
        }
        JsonNode boarded = json(call(staff, school.id(), get(boarding), null).andExpect(status().isOk()));
        call(staff, school.id(), put(boarding), Map.of("occurredAt", boardingTime.plusSeconds(60).toString()))
                .andExpect(status().isConflict());
        call(staff, school.id(), get(boarding + "/history"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        long dropOffId = record(staff, school, dropOff, Map.of("occurredAt", dropOffTime.toString()));
        call(staff, school.id(), get(school.transport()).param("tripDate", day.toString()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(2)));

        String boardingAlert = school.alert(boarded.path("id").asLong());
        call(guardian, null, get(boardingAlert), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("TRANSPORT"))
                .andExpect(jsonPath("$.dueDate").value(day.toString()))
                .andExpect(jsonPath("$.read").value(false))
                .andExpect(jsonPath("$.actorUserId").doesNotExist());
        call(guardian, null, get(school.alert(dropOffId)), null).andExpect(status().isOk());
        call(unrelated, null, get(boardingAlert), null).andExpect(status().isNotFound());
        call(unrelated, null, put(boardingAlert + "/read"), null).andExpect(status().isNotFound());
        call(guardian, null, put(boardingAlert + "/read"), null).andExpect(status().isNoContent());
        call(guardian, null, get(boardingAlert), null).andExpect(jsonPath("$.read").value(true));

        Instant correctedTime = boardingTime.plusSeconds(120);
        Map<String, Object> correction = Map.of("expectedRevision", 1,
                "occurredAt", correctedTime.toString(), "reason", CORRECTION_REASON);
        String correctionUrl = boarding + "/correction";
        long correctionId = record(school.admin(), school, correctionUrl, correction);
        assertThat(record(school.admin(), school, correctionUrl, correction)).isEqualTo(correctionId);
        call(staff, school.id(), put(correctionUrl), Map.of("expectedRevision", 2, "reason", "فیلد حذف‌شده"))
                .andExpect(status().isBadRequest());
        call(staff, school.id(), put(correctionUrl),
                Map.of("expectedRevision", 1, "occurredAt", boardingTime.toString(), "reason", "اصلاح قدیمی"))
                .andExpect(status().isConflict());

        JsonNode history = json(call(staff, school.id(), get(boarding + "/history"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2))));
        assertThat(history.get(0).path("actorUserId").asLong()).isEqualTo(staff.id().value());
        assertThat(history.get(1).path("actorUserId").asLong()).isEqualTo(school.admin().id().value());
        assertThat(Instant.parse(history.get(0).path("occurredAt").asText())).isEqualTo(boardingTime);
        assertThat(Instant.parse(history.get(1).path("occurredAt").asText())).isEqualTo(correctedTime);
        assertThat(history.get(1).path("reason").asText()).isEqualTo(CORRECTION_REASON);

        String correctedAlert = school.alert(correctionId);
        call(guardian, null, get(boardingAlert), null).andExpect(status().isNotFound());
        call(guardian, null, get(correctedAlert), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.read").value(false))
                .andExpect(jsonPath("$.reason").doesNotExist());
        call(guardian, null, get(school.inbox()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[?(@.type == 'TRANSPORT')]", hasSize(2)));

        var voidBody = mapper.createObjectNode().put("expectedRevision", 1).putNull("occurredAt")
                .put("reason", "ثبت اشتباه");
        long voidId = record(school.admin(), school, dropOff + "/correction", voidBody);
        call(staff, school.id(), get(dropOff), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(2)).andExpect(jsonPath("$.occurredAt").isEmpty());
        call(guardian, null, get(school.alert(dropOffId)), null).andExpect(status().isNotFound());
        call(guardian, null, get(school.alert(voidId)), null).andExpect(status().isOk());

        iam.setSchoolEntitlement(school.id(), TRANSPORT, false);
        call(guardian, null, get(correctedAlert), null).andExpect(status().isNotFound());
        iam.setSchoolEntitlement(school.id(), TRANSPORT, true);
        iam.setMembershipActive(school.id(), parentMembership, false);
        call(guardian, null, get(correctedAlert), null).andExpect(status().isNotFound());
        iam.setMembershipActive(school.id(), parentMembership, true);
        jdbc.update("""
                delete from academic.student_guardians
                where school_id = ? and student_id = ? and guardian_user_id = ?
                """, school.id(), student, guardian.id().value());
        call(guardian, null, get(correctedAlert), null).andExpect(status().isNotFound());
        call(guardian, null, put(correctedAlert + "/read"), null).andExpect(status().isNotFound());
    }

    @Test
    void staffCannotUseAnotherSchoolsStudentOrTenant() throws Exception {
        School school = createSchool();
        School other = createSchool();
        iam.setSchoolEntitlement(school.id(), TRANSPORT, true);
        iam.setSchoolEntitlement(other.id(), TRANSPORT, true);
        long foreign = enroll(other);
        LocalDate day = LocalDate.now(SCHOOL_ZONE).minusDays(1);
        Map<String, String> body = Map.of("occurredAt", day.atTime(7, 0).atZone(SCHOOL_ZONE).toInstant().toString());
        call(school.admin(), school.id(), put(school.checkIn(foreign, day, "BOARDING")), body)
                .andExpect(status().isNotFound());
        call(other.admin(), other.id(), put(school.checkIn(foreign, day, "BOARDING")), body)
                .andExpect(status().isBadRequest());
        call(other.admin(), other.id(), get(school.transport() + "/choices"), null)
                .andExpect(status().isBadRequest());
    }

    private long record(User staff, School school, String path, Object body) throws Exception {
        return json(call(staff, school.id(), put(path), body).andExpect(status().isOk())).path("id").asLong();
    }

    private School createSchool() throws Exception {
        User admin = register("مدیر مدرسه");
        long school = json(call(admin, null, post("/api/admin/schools"), Map.of(
                "name", "مدرسه سرویس " + UUID.randomUUID(), "timezone", SCHOOL_ZONE.getId(),
                "locale", "fa-IR", "level", "ELEMENTARY")).andExpect(status().isOk())).path("id").asLong();
        return new School(school, admin);
    }

    private long enroll(School school) throws Exception {
        User student = register("دانش‌آموز سرویس");
        long classId = json(call(school.admin(), school.id(), post(school.adminApi() + "/classes"),
                Map.of("name", "پنجم الف", "gradeLevel", 5)).andExpect(status().isOk())).path("id").asLong();
        return json(call(school.admin(), school.id(), post(school.adminApi() + "/students"),
                Map.of("email", student.email(), "fullName", "دانش‌آموز سرویس", "classId", classId))
                .andExpect(status().isOk())).path("studentId").asLong();
    }

    private void linkGuardian(School school, long student, User guardian) throws Exception {
        call(school.admin(), school.id(), post(school.adminApi() + "/students/" + student + "/guardians"),
                Map.of("guardianUserId", guardian.id().value())).andExpect(status().isOk());
    }

    private User register(String name) throws Exception {
        String email = "transport-" + UUID.randomUUID() + "@example.test";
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

    private record School(long id, User admin) {
        String adminApi() {
            return "/api/admin/schools/" + id;
        }

        String transport() {
            return adminApi() + "/transport-check-ins";
        }

        String checkIn(long student, LocalDate day, String kind) {
            return transport() + "/students/" + student + "/trips/" + day + "/" + kind;
        }

        String inbox() {
            return "/api/me/schools/" + id + "/notifications";
        }

        String alert(long revisionId) {
            return inbox() + "/TRANSPORT-" + revisionId;
        }
    }
}
