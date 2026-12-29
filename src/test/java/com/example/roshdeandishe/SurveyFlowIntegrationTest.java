package com.example.roshdeandishe;

import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.IamFacade.UserId;
import com.example.roshdeandishe.school.SchoolFacade;
import com.example.roshdeandishe.school.SchoolFacade.SchoolId;
import com.example.roshdeandishe.school.SchoolFacade.SchoolStatus;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SurveyFlowIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private IamFacade iam;

    @Autowired
    private SchoolFacade schools;

    @Autowired
    private JdbcTemplate jdbc;

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void disciplineAndSurveyPagesRequireLogin() throws Exception {
        for (String path : List.of("/disciplinary-records", "/my-disciplinary-records", "/manage-surveys", "/surveys")) {
            mvc.perform(get(path)).andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/login"));
        }
    }

    @Test
    void delegatedManagersPublishAndOnlyActiveAudienceRolesCanAccessTheSurvey() throws Exception {
        School school = createSchool();
        School other = createSchool();
        User manager = register();
        User member = register();
        User disciplineOnly = register();
        iam.createCustomRole(school.id(), "SURVEY_COORDINATOR", "مسئول نظرسنجی", List.of("SURVEY_MANAGE"));
        iam.createCustomRole(school.id(), "SURVEY_AUDIENCE", "مخاطب نظرسنجی", List.of("CLASS_VIEW"));
        iam.createCustomRole(other.id(), "OTHER_AUDIENCE", "نقش مدرسهٔ دیگر", List.of("CLASS_VIEW"));
        iam.createCustomRole(school.id(), "DISCIPLINE_COORDINATOR", "مسئول انضباط", List.of("DISCIPLINE_MANAGE"));
        iam.createMembership(manager.id(), school.id(), "SURVEY_COORDINATOR");
        iam.createMembership(disciplineOnly.id(), school.id(), "DISCIPLINE_COORDINATOR");
        long selectedMembership = iam.createMembership(member.id(), school.id(), "SURVEY_AUDIENCE");
        iam.createMembership(member.id(), school.id(), "STUDENT");
        iam.createMembership(member.id(), other.id(), "OTHER_AUDIENCE");

        mvc.perform(get("/manage-surveys").session(manager.session()))
                .andExpect(status().isOk()).andExpect(view().name("manage-surveys"));
        mvc.perform(get("/surveys").session(member.session()))
                .andExpect(status().isOk()).andExpect(view().name("surveys"));
        call(manager.session(), school.id(), get(school.management() + "/audiences"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code=='SURVEY_AUDIENCE')]", hasSize(1)))
                .andExpect(jsonPath("$[?(@.code=='OTHER_AUDIENCE')]", hasSize(0)));
        call(disciplineOnly.session(), school.id(), post(school.management()), publication("SURVEY_AUDIENCE"))
                .andExpect(status().isForbidden());
        call(manager.session(), school.id(), post(school.management()), publication("OTHER_AUDIENCE"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("roleCodes"));
        call(manager.session(), school.id(), post(school.management()), Map.of("question", "زمان جلسه؟",
                "roleCodes", List.of("SURVEY_AUDIENCE"), "options", List.of("صبح", " صبح ")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("options"));

        long survey = publish(school, manager, "SURVEY_AUDIENCE");
        call(manager.session(), school.id(), get(school.management()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(survey));
        call(manager.session(), school.id(), get(school.management() + "/" + survey), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.roleCodes[0]").value("SURVEY_AUDIENCE"));
        call(member.session(), null, get(school.member()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(survey))
                .andExpect(jsonPath("$.items[0].voted").value(false))
                .andExpect(jsonPath("$.items[0].roleCodes").doesNotExist())
                .andExpect(jsonPath("$.items[0].options[0].voteCount").doesNotExist());
        call(manager.session(), null, get(school.member()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
        call(disciplineOnly.session(), school.id(), get(school.management() + "/" + survey + "/results"), null)
                .andExpect(status().isForbidden());

        call(other.admin().session(), other.id(), get(other.management() + "/" + survey + "/results"), null)
                .andExpect(status().isNotFound());
        call(other.admin().session(), other.id(), put(other.management() + "/" + survey + "/closure"), null)
                .andExpect(status().isNotFound());
        call(school.admin().session(), school.id(), get(other.management()), null)
                .andExpect(status().isBadRequest());
        call(member.session(), null, post(other.member() + "/" + survey + "/vote"), Map.of("optionId", 1))
                .andExpect(status().isNotFound());

        iam.setMembershipActive(school.id(), selectedMembership, false);
        call(member.session(), null, get(school.member()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
        call(member.session(), null, post(school.member() + "/" + survey + "/vote"), Map.of("optionId", 1))
                .andExpect(status().isNotFound());
        call(member.session(), null, post(school.member() + "/" + survey + "/reports"), Map.of("reason", "متن گزارش"))
                .andExpect(status().isNotFound());
    }

    @Test
    void concurrentBallotsFromOneAccountCountOnceAndOnlyManagersSeeTotalsAndReports() throws Exception {
        School school = createSchool();
        User member = register();
        User otherMember = register();
        iam.createMembership(member.id(), school.id(), "STUDENT");
        iam.createMembership(member.id(), school.id(), "PARENT");
        iam.createMembership(otherMember.id(), school.id(), "STUDENT");
        long survey = publish(school, school.admin(), "STUDENT", "PARENT");
        String votePath = school.member() + "/" + survey + "/vote";
        String reportPath = school.member() + "/" + survey + "/reports";
        String managementPath = school.management() + "/" + survey;

        call(member.session(), null, post(votePath), Map.of("optionId", 3))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("optionId"));

        MockHttpSession secondSession = login(member.email());
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> ballotAfterStart(member.session(), votePath, 1, ready, start));
            var second = executor.submit(() -> ballotAfterStart(secondSession, votePath, 2, ready, start));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            assertThat(List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(204, 409);
        }

        call(school.admin().session(), school.id(), get(managementPath + "/results"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalVotes").value(1))
                .andExpect(jsonPath("$.options", hasSize(2)))
                .andExpect(jsonPath("$.options[0].userId").doesNotExist());
        call(member.session(), null, get(school.member()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].voted").value(true))
                .andExpect(jsonPath("$.items[0].optionId").doesNotExist())
                .andExpect(jsonPath("$.items[0].totalVotes").doesNotExist())
                .andExpect(jsonPath("$.items[0].options[1].voteCount").doesNotExist());
        call(otherMember.session(), null, get(school.member()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].voted").value(false));
        call(member.session(), school.id(), get(managementPath + "/results"), null)
                .andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("""
                select count(*) from school.survey_participation where school_id = ? and survey_id = ?
                """, Long.class, school.id(), survey)).isEqualTo(1L);
        assertThat(jdbc.queryForList("""
                select column_name from information_schema.columns
                where table_schema = 'school' and table_name = 'survey_participation'
                """, String.class)).containsExactlyInAnyOrder("school_id", "survey_id", "user_id");

        JsonNode closed = json(call(school.admin().session(), school.id(), put(managementPath + "/closure"), null)
                .andExpect(status().isOk()));
        assertThat(closed.path("closedAt").isTextual()).isTrue();
        call(school.admin().session(), school.id(), put(managementPath + "/closure"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.closedAt").value(closed.get("closedAt").asText()));
        call(otherMember.session(), null, post(votePath), Map.of("optionId", 2))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.type").value(endsWith("/survey-closed")));
        call(member.session(), null, post(reportPath), Map.of("reason", "   "))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("reason"));
        call(member.session(), null, post(reportPath), Map.of("reason", "نگرانی دربارهٔ متن پرسش"))
                .andExpect(status().isNoContent());
        call(member.session(), null, post(reportPath), Map.of("reason", "گزارش تکراری"))
                .andExpect(status().isConflict());
        call(member.session(), school.id(), get(managementPath + "/reports"), null).andExpect(status().isForbidden());
        call(school.admin().session(), school.id(), get(managementPath + "/reports"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].reason").value("نگرانی دربارهٔ متن پرسش"))
                .andExpect(jsonPath("$.items[0].reporterUserId").doesNotExist())
                .andExpect(jsonPath("$.items[0].optionId").doesNotExist());
    }

    @Test
    void schoolAndAccountMustBeActiveForSelfService() throws Exception {
        School school = createSchool();
        User member = register();
        iam.createMembership(member.id(), school.id(), "STUDENT");
        long survey = publish(school, school.admin(), "STUDENT");

        schools.setSchoolStatus(new SchoolId(school.id()), SchoolStatus.SUSPENDED);
        call(member.session(), null, post(school.member() + "/" + survey + "/vote"), Map.of("optionId", 1))
                .andExpect(status().isNotFound());
        schools.setSchoolStatus(new SchoolId(school.id()), SchoolStatus.ACTIVE);
        jdbc.update("update iam.users set status = 'SUSPENDED' where id = ?", member.id().value());
        call(member.session(), null, get(school.member()), null).andExpect(status().isForbidden());
    }

    private int ballotAfterStart(MockHttpSession session, String path, int optionId, CountDownLatch ready,
                                 CountDownLatch start) throws Exception {
        ready.countDown();
        if (!start.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Concurrent vote was never started");
        }
        return call(session, null, post(path), Map.of("optionId", optionId)).andReturn().getResponse().getStatus();
    }

    private long publish(School school, User publisher, String... roles) throws Exception {
        return json(call(publisher.session(), school.id(), post(school.management()), publication(roles))
                .andExpect(status().isCreated())).get("id").asLong();
    }

    private static Map<String, Object> publication(String... roles) {
        return Map.of("question", "کدام زمان برای جلسه مناسب است؟", "options", List.of("صبح", "ظهر"),
                "roleCodes", List.of(roles));
    }

    private School createSchool() throws Exception {
        User admin = register();
        long id = json(call(admin.session(), null, post("/api/admin/schools"), Map.of(
                "name", "مدرسهٔ نظرسنجی", "timezone", "Asia/Tehran", "locale", "fa-IR", "level", "ELEMENTARY"))
                .andExpect(status().isOk())).get("id").asLong();
        return new School(id, admin);
    }

    private User register() throws Exception {
        String email = "surveys-" + UUID.randomUUID() + "@example.test";
        call(null, null, post("/api/auth/register"),
                Map.of("email", email, "password", "password123", "fullName", "عضو آزمایشی"))
                .andExpect(status().isOk());
        MockHttpSession session = login(email);
        long id = json(call(session, null, get("/api/me"), null).andExpect(status().isOk())).get("userId").asLong();
        return new User(new UserId(id), email, session);
    }

    private MockHttpSession login(String email) throws Exception {
        return (MockHttpSession) call(null, null, post("/api/auth/login"),
                Map.of("email", email, "password", "password123"))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
    }

    private ResultActions call(MockHttpSession session, Long schoolId, MockHttpServletRequestBuilder request, Object body)
            throws Exception {
        if (session != null) {
            request.session(session);
        }
        if (schoolId != null) {
            request.header("X-School-ID", schoolId);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));
        }
        return mvc.perform(request.with(csrf()));
    }

    private JsonNode json(ResultActions results) throws Exception {
        return mapper.readTree(results.andReturn().getResponse().getContentAsByteArray());
    }

    private record User(UserId id, String email, MockHttpSession session) {}

    private record School(long id, User admin) {
        String management() {
            return "/api/admin/schools/" + id + "/surveys";
        }

        String member() {
            return "/api/me/schools/" + id + "/surveys";
        }
    }
}
