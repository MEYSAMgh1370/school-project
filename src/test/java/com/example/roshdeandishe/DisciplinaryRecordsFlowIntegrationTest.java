package com.example.roshdeandishe;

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
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DisciplinaryRecordsFlowIntegrationTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void authorizedStaffFinalizeAndCorrectWhileFamilySeesOnlyTheCurrentFinalizedRecord() throws Exception {
        School school = createSchool();
        User student = register("دانش‌آموز");
        long studentId = enroll(school, student, createClass(school));
        User parent = register("سرپرست");
        long parentUserId = addMembership(school, parent, "PARENT").get("userId").asLong();
        linkGuardian(school, studentId, parentUserId);

        User staff = register("مسئول انضباط");
        grantRole(school, "DISCIPLINE_STAFF", "DISCIPLINE_MANAGE");
        long staffUserId = addMembership(school, staff, "DISCIPLINE_STAFF").get("userId").asLong();
        long recordId = createDraft(school, studentId);
        String record = school.discipline() + "/" + recordId;

        request(staff, get("/disciplinary-records"), null)
                .andExpect(status().isOk()).andExpect(view().name("disciplinary-records"));
        request(student, get("/my-disciplinary-records"), null)
                .andExpect(status().isOk()).andExpect(view().name("my-disciplinary-records"));
        adminRequest(school, staff, get(school.discipline() + "/students"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(studentId))
                .andExpect(jsonPath("$[0].name").value(student.name()))
                .andExpect(jsonPath("$[0].userId").doesNotExist())
                .andExpect(jsonPath("$[0].email").doesNotExist());
        request(student, get(school.family() + "/students"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(studentId))
                .andExpect(jsonPath("$[0].name").value(student.name()));
        request(parent, get(school.family() + "/students"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(studentId))
                .andExpect(jsonPath("$[0].name").value(student.name()));

        adminRequest(school, staff, get(school.discipline()).param("studentId", Long.toString(studentId)), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(recordId))
                .andExpect(jsonPath("$[0].revision").value(1));
        request(student, get(school.family()), null).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        request(parent, get(school.family()), null).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));

        String finalizedAt = json(adminRequest(school, staff, put(record + "/finalization"), Map.of("expectedRevision", 1))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2)))
                .get("finalizedAt").asText();
        request(student, get(school.family()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(recordId))
                .andExpect(jsonPath("$[0].details").value("شرح اولیه"))
                .andExpect(jsonPath("$[0].revision").doesNotExist())
                .andExpect(jsonPath("$[0].actorUserId").doesNotExist())
                .andExpect(jsonPath("$[0].actorName").doesNotExist());
        request(parent, get(school.family()).param("studentId", Long.toString(studentId)), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(recordId));
        request(parent, get(school.family()).param("beforeId", Long.toString(recordId)), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        adminRequest(school, parent, get(record + "/revisions"), null).andExpect(status().isForbidden());

        adminRequest(school, staff, put(record + "/correction"), correction(2, " "))
                .andExpect(status().isBadRequest());
        adminRequest(school, staff, put(record + "/correction"), correction(2, "اصلاح گزارش"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(3))
                .andExpect(jsonPath("$.finalizedAt").value(finalizedAt));
        adminRequest(school, staff, put(record + "/correction"), correction(2, "درخواست قدیمی"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type", endsWith("disciplinary-record-changed")));

        request(parent, get(school.family()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].details").value("شرح اصلاح‌شده"))
                .andExpect(jsonPath("$[0].reason").doesNotExist());
        adminRequest(school, staff, get(record + "/revisions"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].action").value("CORRECTED"))
                .andExpect(jsonPath("$[0].actorUserId").value(staffUserId))
                .andExpect(jsonPath("$[0].actorName").value(staff.name()))
                .andExpect(jsonPath("$[0].reason").value("اصلاح گزارش"))
                .andExpect(jsonPath("$[0].recordedAt").isString())
                .andExpect(jsonPath("$[1].action").value("FINALIZED"))
                .andExpect(jsonPath("$[2].action").value("CREATED"))
                .andExpect(jsonPath("$[2].details").value("شرح اولیه"));
    }

    @Test
    void deniesOtherTenantsPeersSurveyManagersAndGuardiansWhoLoseAccess() throws Exception {
        School school = createSchool();
        School otherSchool = createSchool();
        long classId = createClass(school);
        User student = register("دانش‌آموز");
        long studentId = enroll(school, student, classId);
        User peer = register("هم‌کلاسی");
        long peerId = enroll(school, peer, classId);
        long foreignStudent = enroll(otherSchool, register("دانش‌آموز مدرسهٔ دیگر"), createClass(otherSchool));
        long recordId = createDraft(school, studentId);
        String record = school.discipline() + "/" + recordId;
        adminRequest(school, school.admin(), put(record + "/finalization"), Map.of("expectedRevision", 1))
                .andExpect(status().isOk());

        request(peer, get(school.family()).param("studentId", Long.toString(studentId)), null)
                .andExpect(status().isNotFound());
        request(peer, get(school.family() + "/students"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(peerId));
        request(student, get(otherSchool.family()).param("studentId", Long.toString(studentId)), null)
                .andExpect(status().isNotFound());
        request(student, get(otherSchool.family() + "/students"), null).andExpect(status().isNotFound());
        adminRequest(school, school.admin(), get(otherSchool.discipline()), null).andExpect(status().isBadRequest());
        adminRequest(school, school.admin(), get(otherSchool.discipline() + "/students"), null)
                .andExpect(status().isBadRequest());
        adminRequest(otherSchool, otherSchool.admin(), get(otherSchool.discipline() + "/students"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(foreignStudent));
        adminRequest(school, school.admin(), post(school.discipline()), draft(foreignStudent))
                .andExpect(status().isNotFound());
        adminRequest(otherSchool, otherSchool.admin(), get(otherSchool.discipline() + "/" + recordId + "/revisions"), null)
                .andExpect(status().isNotFound());
        adminRequest(otherSchool, otherSchool.admin(),
                put(otherSchool.discipline() + "/" + recordId + "/correction"), correction(2, "مدرسهٔ دیگر"))
                .andExpect(status().isNotFound());

        grantRole(school, "SURVEY_STAFF", "SURVEY_MANAGE");
        User surveyManager = register("مسئول نظرسنجی");
        addMembership(school, surveyManager, "SURVEY_STAFF");
        adminRequest(school, surveyManager, get(school.discipline()), null).andExpect(status().isForbidden());
        adminRequest(school, surveyManager, get(school.discipline() + "/students"), null)
                .andExpect(status().isForbidden());
        adminRequest(school, surveyManager, post(school.discipline()), draft(studentId))
                .andExpect(status().isForbidden());

        User parent = register("سرپرست");
        JsonNode parentMembership = addMembership(school, parent, "PARENT");
        long parentId = parentMembership.get("userId").asLong();
        long membershipId = parentMembership.get("membershipId").asLong();
        addMembership(school, parent, "TEACHER");
        linkGuardian(school, studentId, parentId);
        request(parent, get(school.family()), null).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        jdbc.update("delete from academic.student_guardians where school_id = ? and student_id = ? and guardian_user_id = ?",
                school.id(), studentId, parentId);
        request(parent, get(school.family()).param("studentId", Long.toString(studentId)), null)
                .andExpect(status().isNotFound());
        request(parent, get(school.family() + "/students"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));

        linkGuardian(school, studentId, parentId);
        adminRequest(school, school.admin(), patch(school.adminApi() + "/memberships/" + membershipId + "/active"),
                Map.of("active", false)).andExpect(status().isOk());
        request(parent, get(school.family()).param("studentId", Long.toString(studentId)), null)
                .andExpect(status().isNotFound());
        request(parent, get(school.family() + "/students"), null).andExpect(status().isNotFound());

        jdbc.update("update school.schools set status = 'SUSPENDED' where id = ?", school.id());
        request(student, get(school.family()), null).andExpect(status().isNotFound());
        request(student, get(school.family() + "/students"), null).andExpect(status().isNotFound());
    }

    private School createSchool() throws Exception {
        User admin = register("مدیر مدرسه");
        long schoolId = id(request(admin, post("/api/admin/schools"), Map.of(
                "name", "مدرسه انضباط " + UUID.randomUUID(), "timezone", "Asia/Tehran", "locale", "fa-IR",
                "level", "ELEMENTARY")).andExpect(status().isOk()));
        return new School(schoolId, admin);
    }

    private long createClass(School school) throws Exception {
        return id(adminRequest(school, school.admin(), post(school.adminApi() + "/classes"),
                Map.of("name", "پنجم الف", "gradeLevel", 5)).andExpect(status().isOk()));
    }

    private long enroll(School school, User student, long classId) throws Exception {
        return json(adminRequest(school, school.admin(), post(school.adminApi() + "/students"),
                Map.of("email", student.email(), "fullName", student.name(), "classId", classId))
                .andExpect(status().isOk())).get("studentId").asLong();
    }

    private void grantRole(School school, String role, String permission) throws Exception {
        adminRequest(school, school.admin(), post(school.adminApi() + "/roles"), Map.of(
                "code", role, "displayName", role, "permissionCodes", List.of(permission)))
                .andExpect(status().isOk());
    }

    private JsonNode addMembership(School school, User user, String role) throws Exception {
        return json(adminRequest(school, school.admin(), post(school.adminApi() + "/memberships"),
                Map.of("email", user.email(), "fullName", user.name(), "roleCode", role)).andExpect(status().isOk()));
    }

    private void linkGuardian(School school, long studentId, long parentId) throws Exception {
        adminRequest(school, school.admin(), post(school.adminApi() + "/students/" + studentId + "/guardians"),
                Map.of("guardianUserId", parentId)).andExpect(status().isOk());
    }

    private long createDraft(School school, long studentId) throws Exception {
        return id(adminRequest(school, school.admin(), post(school.discipline()), draft(studentId))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.revision").value(1)));
    }

    private static Map<String, ?> draft(long studentId) {
        return Map.of("studentId", studentId, "incidentDate", "2026-12-23", "title", "گزارش انضباطی", "details", "شرح اولیه");
    }

    private static Map<String, ?> correction(long revision, String reason) {
        return Map.of("expectedRevision", revision, "incidentDate", "2026-12-22", "title", "گزارش اصلاح‌شده",
                "details", "شرح اصلاح‌شده", "reason", reason);
    }

    private User register(String name) throws Exception {
        String email = "discipline." + UUID.randomUUID() + "@roshdeandishe.test";
        String password = "password123";
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("email", email, "password", password, "fullName", name))))
                .andExpect(status().isOk());
        MockHttpSession session = (MockHttpSession) mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
        assertThat(session).isNotNull();
        return new User(email, name, session);
    }

    private ResultActions adminRequest(School school, User actor, MockHttpServletRequestBuilder request,
                                       Map<String, ?> body) throws Exception {
        return request(actor, request.header("X-School-ID", school.id()), body);
    }

    private ResultActions request(User actor, MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        request.session(actor.session()).with(csrf());
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));
        }
        return mvc.perform(request);
    }

    private long id(ResultActions result) throws Exception {
        return json(result).get("id").asLong();
    }

    private JsonNode json(ResultActions result) throws Exception {
        return mapper.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private record School(long id, User admin) {
        String adminApi() {
            return "/api/admin/schools/" + id;
        }

        String discipline() {
            return adminApi() + "/disciplinary-records";
        }

        String family() {
            return "/api/me/schools/" + id + "/disciplinary-records";
        }
    }

    private record User(String email, String name, MockHttpSession session) {}
}
