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
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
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
class SupportTicketFlowIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private IamFacade iam;

    @Autowired
    private SchoolFacade schools;

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void teacherAndDelegatedSupportStaffCanExchangeRepliesAndReadTheClosedThread() throws Exception {
        School school = createSchool();
        User teacher = register("معلم آزمایشی");
        iam.createMembership(teacher.id(), school.id(), "TEACHER");
        User support = delegateSupport(school);

        for (String path : List.of("/support-tickets", "/manage-support-tickets")) {
            mvc.perform(get(path)).andExpect(redirectedUrl("/login"));
        }
        call(teacher, null, get("/support-tickets"), null).andExpect(status().isOk())
                .andExpect(view().name("support-tickets")).andExpect(model().attribute("staff", false));
        call(support, null, get("/manage-support-tickets"), null).andExpect(status().isOk())
                .andExpect(view().name("support-tickets")).andExpect(model().attribute("staff", true));

        JsonNode opened = json(call(teacher, null, post(school.member()), Map.of(
                "subject", "  برنامهٔ کلاس  ", "body", "  برنامهٔ کلاس نمایش داده نمی‌شود.  "))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subject").value("برنامهٔ کلاس"))
                .andExpect(jsonPath("$.status").value("OPEN")));
        long id = opened.get("id").asLong();
        String memberTicket = school.member() + "/" + id;
        String staffTicket = school.staff() + "/" + id;

        call(teacher, null, get(school.member()).param("status", "OPEN"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(id));
        call(support, school.id(), get(school.staff()).param("status", "OPEN"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].requesterName").value("معلم آزمایشی"));
        call(school.admin(), school.id(), get(staffTicket), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
        call(support, school.id(), get(staffTicket + "/replies"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].body").value("برنامهٔ کلاس نمایش داده نمی‌شود."))
                .andExpect(jsonPath("$.items[0].authorType").value("REQUESTER"));

        call(support, school.id(), post(staffTicket + "/replies"), Map.of("body", "برنامهٔ کلاس به‌روز شد."))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.authorType").value("SUPPORT"));
        call(teacher, null, post(memberTicket + "/replies"), Map.of("body", "اکنون برنامه نمایش داده می‌شود."))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.authorType").value("REQUESTER"));

        JsonNode closed = json(call(support, school.id(), put(staffTicket + "/closure"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CLOSED")));
        assertThat(closed.path("closedAt").isTextual()).isTrue();
        call(support, school.id(), put(staffTicket + "/closure"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.closedAt").value(closed.get("closedAt").asText()));
        call(teacher, null, get(memberTicket), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CLOSED"));
        call(teacher, null, get(school.member()).param("status", "OPEN"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
        call(support, school.id(), get(school.staff()).param("status", "CLOSED"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(id));
        call(teacher, null, post(memberTicket + "/replies"), Map.of("body", "درخواست دوباره"))
                .andExpect(status().isConflict());
        call(support, school.id(), post(staffTicket + "/replies"), Map.of("body", "پاسخ دوباره"))
                .andExpect(status().isConflict());
        call(teacher, null, get(memberTicket + "/replies"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(3)))
                .andExpect(jsonPath("$.items[0].body").value("اکنون برنامه نمایش داده می‌شود."))
                .andExpect(jsonPath("$.items[1].body").value("برنامهٔ کلاس به‌روز شد."))
                .andExpect(jsonPath("$.items[2].body").value("برنامهٔ کلاس نمایش داده نمی‌شود."));
    }

    @Test
    void ticketAccessRequiresOwnershipOrSupportPermissionInTheRequestedSchool() throws Exception {
        School school = createSchool();
        School otherSchool = createSchool();
        User requester = register("درخواست‌کننده");
        long membership = iam.createMembership(requester.id(), school.id(), "STUDENT");
        iam.createMembership(requester.id(), otherSchool.id(), "PARENT");
        User peer = register("عضو دیگر");
        iam.createCustomRole(school.id(), "TICKET_TEST_SURVEY", "مسئول نظرسنجی", List.of("SURVEY_MANAGE"));
        iam.createMembership(peer.id(), school.id(), "TICKET_TEST_SURVEY");
        long id = open(school, requester);
        String memberTicket = school.member() + "/" + id;
        String staffTicket = school.staff() + "/" + id;

        call(peer, null, get(school.member()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
        call(peer, null, get(memberTicket), null).andExpect(status().isNotFound());
        call(peer, null, get(memberTicket + "/replies"), null).andExpect(status().isNotFound());
        call(peer, null, post(memberTicket + "/replies"), Map.of("body", "پاسخ عضو دیگر"))
                .andExpect(status().isNotFound());
        call(peer, school.id(), get(school.staff()), null).andExpect(status().isForbidden());
        call(peer, school.id(), post(staffTicket + "/replies"), Map.of("body", "پاسخ بدون مجوز"))
                .andExpect(status().isForbidden());
        call(peer, school.id(), put(staffTicket + "/closure"), null).andExpect(status().isForbidden());

        call(requester, school.id(), get(otherSchool.member() + "/" + id), null).andExpect(status().isNotFound());
        call(otherSchool.admin(), otherSchool.id(), get(otherSchool.staff() + "/" + id + "/replies"), null)
                .andExpect(status().isNotFound());
        call(otherSchool.admin(), otherSchool.id(), put(otherSchool.staff() + "/" + id + "/closure"), null)
                .andExpect(status().isNotFound());
        call(school.admin(), school.id(), get(otherSchool.staff()), null).andExpect(status().isBadRequest());
        call(school.admin(), null, get(school.staff()), null).andExpect(status().isBadRequest());

        iam.setMembershipActive(school.id(), membership, false);
        call(requester, null, get(memberTicket + "/replies"), null).andExpect(status().isForbidden());
        call(requester, null, post(memberTicket + "/replies"), Map.of("body", "عضویت غیرفعال"))
                .andExpect(status().isForbidden());
        call(school.admin(), school.id(), get(staffTicket + "/replies"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(1)));
    }

    @Test
    void invalidInputAndSuspensionPreventSupportWrites() throws Exception {
        School school = createSchool();
        User member = register("ولی آزمایشی");
        iam.createMembership(member.id(), school.id(), "PARENT");

        call(null, null, post(school.member()), Map.of("subject", "درخواست", "body", "شرح درخواست"))
                .andExpect(status().isForbidden());
        call(member, null, post(school.member()), Map.of("subject", "   ", "body", "شرح درخواست"))
                .andExpect(status().isBadRequest());
        call(member, null, post(school.member()), Map.of("subject", "س".repeat(161), "body", "شرح درخواست"))
                .andExpect(status().isBadRequest());
        call(member, null, post(school.member()), Map.of("subject", "درخواست", "body", "س".repeat(4001)))
                .andExpect(status().isBadRequest());
        call(member, null, get(school.member()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
        call(member, null, get(school.member()).param("page", "-1"), null).andExpect(status().isBadRequest());

        long id = open(school, member);
        String replies = school.member() + "/" + id + "/replies";
        call(member, null, post(replies), Map.of("body", "  ")).andExpect(status().isBadRequest());
        call(member, null, get(replies), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(1)));

        schools.setSchoolStatus(new SchoolId(school.id()), SchoolStatus.SUSPENDED);
        call(member, null, post(replies), Map.of("body", "پاسخ هنگام تعلیق"))
                .andExpect(status().isNotFound());
        call(school.admin(), school.id(), put(school.staff() + "/" + id + "/closure"), null)
                .andExpect(status().isNotFound());
    }

    @Test
    void competingCloseAndReplyPersistOnlyRepliesAcceptedBeforeClosure() throws Exception {
        School school = createSchool();
        User member = register("دانش‌آموز آزمایشی");
        iam.createMembership(member.id(), school.id(), "STUDENT");
        long id = open(school, member);
        String memberTicket = school.member() + "/" + id;
        String staffTicket = school.staff() + "/" + id;
        String lastBody = "پاسخ هم‌زمان";

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        int replyStatus;
        JsonNode closed;
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var reply = executor.submit(() -> {
                awaitStart(ready, start);
                return call(member, null, post(memberTicket + "/replies"), Map.of("body", lastBody))
                        .andReturn().getResponse().getStatus();
            });
            var close = executor.submit(() -> {
                awaitStart(ready, start);
                return json(call(school.admin(), school.id(), put(staffTicket + "/closure"), null)
                        .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CLOSED")));
            });
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            replyStatus = reply.get(30, TimeUnit.SECONDS);
            closed = close.get(30, TimeUnit.SECONDS);
        }

        assertThat(replyStatus).isIn(201, 409);
        JsonNode replies = json(call(member, null, get(memberTicket + "/replies"), null)
                .andExpect(status().isOk())).get("items");
        assertThat(replies.size()).isEqualTo(replyStatus == 201 ? 2 : 1);
        if (replyStatus == 201) {
            assertThat(replies.get(0).get("body").asText()).isEqualTo(lastBody);
            assertThat(Instant.parse(replies.get(0).get("createdAt").asText()))
                    .isBeforeOrEqualTo(Instant.parse(closed.get("closedAt").asText()));
        }
        call(member, null, post(memberTicket + "/replies"), Map.of("body", "پاسخ دیرهنگام"))
                .andExpect(status().isConflict());
    }

    private static void awaitStart(CountDownLatch ready, CountDownLatch start) throws InterruptedException {
        ready.countDown();
        if (!start.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Concurrent ticket requests did not start");
        }
    }

    private long open(School school, User requester) throws Exception {
        return json(call(requester, null, post(school.member()), Map.of("subject", "درخواست پشتیبانی", "body", "شرح درخواست"))
                .andExpect(status().isCreated())).get("id").asLong();
    }

    private User delegateSupport(School school) throws Exception {
        User support = register("مسئول پشتیبانی");
        iam.createCustomRole(school.id(), "TICKET_SUPPORT", "مسئول پشتیبانی", List.of("SUPPORT_TICKET_MANAGE"));
        iam.createMembership(support.id(), school.id(), "TICKET_SUPPORT");
        return support;
    }

    private School createSchool() throws Exception {
        User admin = register("مدیر مدرسه");
        long id = json(call(admin, null, post("/api/admin/schools"), Map.of(
                "name", "مدرسهٔ آزمایشی تیکت", "timezone", "Asia/Tehran", "locale", "fa-IR", "level", "ELEMENTARY"))
                .andExpect(status().isOk())).get("id").asLong();
        return new School(id, admin);
    }

    private User register(String name) throws Exception {
        String email = "support-" + UUID.randomUUID() + "@example.test";
        call(null, null, post("/api/auth/register"), Map.of("email", email, "password", "password123", "fullName", name))
                .andExpect(status().isOk());
        MockHttpSession session = (MockHttpSession) call(null, null, post("/api/auth/login"),
                Map.of("email", email, "password", "password123"))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
        long id = json(mvc.perform(get("/api/me").session(session)).andExpect(status().isOk())).get("userId").asLong();
        return new User(new UserId(id), session);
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

    private record User(UserId id, MockHttpSession session) {}

    private record School(long id, User admin) {
        String member() {
            return "/api/me/schools/" + id + "/support-tickets";
        }

        String staff() {
            return "/api/admin/schools/" + id + "/support-tickets";
        }
    }
}
