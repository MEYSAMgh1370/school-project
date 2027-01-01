package com.example.roshdeandishe;

import com.example.roshdeandishe.iam.IamFacade;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SchoolCommunicationsFlowIntegrationTest {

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
    void videoUsesTheStoryAudienceAndLifetime() throws Exception {
        School school = createSchool();
        User student = register();
        addMember(school, student, "STUDENT");
        byte[] bytes;
        try (var stream = getClass().getResourceAsStream("/story.mp4")) {
            bytes = stream.readAllBytes();
        }
        var metadata = new MockMultipartFile("post", "post.json", "application/json",
                mapper.writeValueAsBytes(Map.of("kind", "STORY", "audience", "ROLES",
                        "roleCodes", List.of("STUDENT"), "requestId", "a".repeat(32))));
        call(school.admin(), school, multipart(school.posts()).file(metadata)
                .file("video", new byte[32]), null).andExpect(status().isBadRequest());
        var story = json(call(school.admin(), school, multipart(school.posts()).file(metadata)
                .file("video", bytes), null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.hasVideo").value(true)).andExpect(jsonPath("$.body").value("")));
        long id = story.get("id").asLong();
        call(student, null, get(school.feed() + "?kind=STORY"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].authorName").value("عضو آزمایشی"))
                .andExpect(jsonPath("$.items[0].authorUserId").doesNotExist())
                .andExpect(jsonPath("$.items[0].email").doesNotExist());
        call(school.admin(), null, get(school.feed() + "?kind=STORY"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
        String path = "/" + id + "/video";
        call(student, null, get(school.feed() + path), null).andExpect(status().isOk())
                .andExpect(content().contentType("video/mp4")).andExpect(content().bytes(bytes))
                .andExpect(header().string("Cache-Control", containsString("no-store")));
        call(school.admin(), null, get(school.feed() + path), null).andExpect(status().isNotFound());
        call(school.admin(), school, get(school.posts() + path), null).andExpect(content().bytes(bytes));
        School other = createSchool();
        call(other.admin(), other, get(other.posts() + path), null).andExpect(status().isNotFound());
        jdbc.update("update school.posts set published_at = now() - interval '25 hours', expires_at = now() where id = ?", id);
        call(student, null, get(school.feed() + path), null).andExpect(status().isNotFound());
        call(school.admin(), school, delete(school.posts() + "/" + id), null).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from school.story_videos where post_id = ?", Long.class, id))
                .isZero();
    }

    @Test
    void audienceDependsOnActiveRolesInThePathSchoolAndWithdrawalIsTenantScoped() throws Exception {
        School school = createSchool();
        School other = createSchool();
        User publisher = register();
        User student = register();
        User teacher = register();
        String publisherRole = "PLATFORM_POST_PUBLISHER";
        iam.createCustomRole(school.id(), publisherRole, "مسئول اطلاع‌رسانی", List.of("SCHOOL_POST_MANAGE"));
        addMember(school, publisher, publisherRole);
        addMember(school, student, "STUDENT");
        addMember(school, teacher, "TEACHER");
        addMember(other, student, "STUDENT");
        long additionalRole = addMember(school, student, publisherRole);

        call(publisher, school, get(school.posts() + "/audiences"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code=='" + publisherRole + "')].displayName",
                        hasSize(1)));
        call(teacher, school, post(school.posts()), postBody("ANNOUNCEMENT", "ALL", List.of(), "پیام ممنوع"))
                .andExpect(status().isForbidden());
        call(publisher, school, post(school.posts()), postBody("ANNOUNCEMENT", "ROLES", List.of("PLATFORM_ADMIN"), "مخاطب نامعتبر"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("roleCodes"));

        long announcement = json(call(publisher, school, post(school.posts()),
                postBody("ANNOUNCEMENT", "ROLES", List.of(publisherRole), "جلسهٔ انتشار"))
                .andExpect(status().isCreated())).get("id").asLong();
        call(publisher, school, post(school.posts()), postBody("ANNOUNCEMENT", "ALL", List.of(), "خبر مدرسه"))
                .andExpect(status().isCreated());

        call(student, null, get(school.feed()).param("q", "جلسه"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value(announcement))
                .andExpect(jsonPath("$.items[0].roleCodes").doesNotExist());
        call(teacher, null, get(school.feed()), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].title").value("خبر مدرسه"));
        call(other.admin(), null, get(school.feed()), null).andExpect(status().isForbidden());
        call(student, null, get(other.feed()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));

        iam.setMembershipActive(school.id(), additionalRole, false);
        call(student, null, get(school.feed()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(1)));
        call(other.admin(), other, delete(other.posts() + "/" + announcement), null)
                .andExpect(status().isNotFound());
        call(publisher, school, delete(school.posts() + "/" + announcement), null)
                .andExpect(status().isNoContent());
        call(publisher, school, get(school.posts()).param("q", "جلسه"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void storiesExpireAndPagesAreReachableWithoutExposingPostsOnTheSchoolEntry() throws Exception {
        School school = createSchool();
        mvc.perform(get("/school-feed")).andExpect(status().is3xxRedirection());
        mvc.perform(get(school.feed())).andExpect(status().isForbidden());
        call(school.admin(), null, get("/school-posts"), null)
                .andExpect(status().isOk()).andExpect(view().name("school-posts"))
                .andExpect(content().string(containsString("href=\"/school-feed\"")));
        call(school.admin(), null, get("/school-feed"), null)
                .andExpect(status().isOk()).andExpect(view().name("school-feed"));

        JsonNode story = json(call(school.admin(), school, post(school.posts()),
                postBody("STORY", "ALL", List.of(), "داستان اعضای مدرسه"))
                .andExpect(status().isCreated()));
        assertThat(Duration.between(Instant.parse(story.get("publishedAt").asText()),
                Instant.parse(story.get("expiresAt").asText()))).isEqualTo(Duration.ofHours(24));
        call(school.admin(), null, get(school.feed()).param("kind", "STORY"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(1)));
        mvc.perform(get(school.entry())).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("داستان اعضای مدرسه"))));

        jdbc.update("""
                update school.posts set published_at = now() - interval '25 hours',
                    expires_at = now() - interval '1 hour' where id = ?
                """, story.get("id").asLong());
        call(school.admin(), null, get(school.feed()).param("kind", "STORY"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
        call(school.admin(), school, get(school.posts()).param("kind", "STORY"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void aRetriedPublicationReturnsTheSamePostAndCannotRestoreItAfterWithdrawal() throws Exception {
        School school = createSchool();
        Map<String, Object> payload = new java.util.HashMap<>(
                postBody("ANNOUNCEMENT", "ALL", List.of(), "پیام آزمایشی"));
        payload.put("requestId", "1".repeat(32));
        long id = json(call(school.admin(), school, post(school.posts()), payload)
                .andExpect(status().isCreated())).get("id").asLong();
        call(school.admin(), school, post(school.posts()), payload)
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(id));
        call(school.admin(), school, get(school.posts()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(1)));
        call(school.admin(), school, delete(school.posts() + "/" + id), null)
                .andExpect(status().isNoContent());
        call(school.admin(), school, post(school.posts()), payload)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value(endsWith("/school-post-not-found")));
        call(school.admin(), school, get(school.posts()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
        payload.put("requestId", "2".repeat(32));
        long newId = json(call(school.admin(), school, post(school.posts()), payload)
                .andExpect(status().isCreated())).get("id").asLong();
        assertThat(newId).isNotEqualTo(id);
    }

    @Test
    void csrfRejectionsAreMarkedAndLeavePostsAndPortalDraftsUnchanged() throws Exception {
        School school = createSchool();
        mvc.perform(post(school.posts()).session(school.admin().session()).header("X-School-ID", school.id())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(postBody("ANNOUNCEMENT", "ALL", List.of(), "خبر مدرسه")))
                        .with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden())
                .andExpect(header().string("X-CSRF-Rejected", "true"));
        String portal = school.adminApi() + "/public-portal";
        mvc.perform(put(portal).session(school.admin().session()).header("X-School-ID", school.id())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("expectedRevision", 0, "introduction", "معرفی"))))
                .andExpect(status().isForbidden())
                .andExpect(header().string("X-CSRF-Rejected", "true"));
        call(school.admin(), school, get(school.posts()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
        call(school.admin(), school, get(portal), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(0));
    }

    @Test
    void onlyApprovedPortalRevisionsReachAnonymousVisitorsAndWithdrawalRemovesThem() throws Exception {
        School school = createSchool();
        User publisher = register();
        call(school.admin(), school, get(school.adminApi() + "/permissions"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code=='SCHOOL_PORTAL_MANAGE')]").isEmpty());
        call(school.admin(), school, post(school.adminApi() + "/roles"), Map.of(
                "code", "PORTAL_EDITOR", "displayName", "مسئول اطلاع‌رسانی",
                "permissionCodes", List.of("SCHOOL_PORTAL_MANAGE"))).andExpect(status().isBadRequest());
        iam.createCustomRole(school.id(), "PORTAL_EDITOR", "مسئول اطلاع‌رسانی",
                List.of("SCHOOL_POST_MANAGE"));
        addMember(school, publisher, "PORTAL_EDITOR");
        String portal = school.adminApi() + "/public-portal";
        String publication = portal + "/publication";
        call(publisher, school, get(portal), null).andExpect(status().isForbidden());
        call(school.admin(), null, get("/school-portal"), null)
                .andExpect(status().isOk()).andExpect(view().name("school-portal"));
        call(school.admin(), school, get(portal), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(0));
        long first = revision(call(school.admin(), school, put(portal),
                Map.of("expectedRevision", 0, "introduction", "معرفی <b>مدرسه</b>", "phone", "02112345678"))
                .andExpect(status().isOk()));
        mvc.perform(get(school.entry())).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("02112345678"))));
        call(publisher, school, post(publication), Map.of("expectedRevision", first))
                .andExpect(status().isForbidden());

        long published = revision(call(school.admin(), school, post(publication), Map.of("expectedRevision", first))
                .andExpect(status().isOk()));
        mvc.perform(get(school.entry())).andExpect(status().isOk())
                .andExpect(content().string(containsString("معرفی &lt;b&gt;مدرسه&lt;/b&gt;")))
                .andExpect(content().string(containsString("02112345678")));

        long revised = revision(call(school.admin(), school, put(portal),
                Map.of("expectedRevision", published, "introduction", "پیش‌نویس جدید"))
                .andExpect(status().isOk()));
        call(school.admin(), school, post(publication), Map.of("expectedRevision", published))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.type").value(endsWith("portal-revision-changed")));
        mvc.perform(get(school.entry())).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("پیش‌نویس جدید"))))
                .andExpect(content().string(containsString("02112345678")));

        SchoolId id = new SchoolId(school.id());
        schools.setSchoolStatus(id, SchoolStatus.SUSPENDED);
        mvc.perform(get(school.entry())).andExpect(status().isNotFound())
                .andExpect(content().string(not(containsString("02112345678"))));
        schools.setSchoolStatus(id, SchoolStatus.ACTIVE);
        call(school.admin(), school, delete(publication), Map.of("expectedRevision", revised))
                .andExpect(status().isOk());
        mvc.perform(get(school.entry())).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("02112345678"))))
                .andExpect(content().string(containsString("href=\"/login\"")));
    }

    private static Map<String, Object> postBody(String kind, String audience, List<String> roles, String title) {
        return Map.of("kind", kind, "audience", audience, "roleCodes", roles, "title", title, "body", "متن آزمایشی پیام");
    }

    private School createSchool() throws Exception {
        User admin = register();
        String slug = "comm-" + UUID.randomUUID().toString().substring(0, 8);
        long id = json(call(admin, null, post("/api/admin/schools"), Map.of(
                "name", "مدرسهٔ ارتباطات", "timezone", "Asia/Tehran", "locale", "fa-IR",
                "level", "ELEMENTARY", "slug", slug)).andExpect(status().isOk())).get("id").asLong();
        return new School(id, slug, admin);
    }

    private User register() throws Exception {
        String email = "communications-" + UUID.randomUUID() + "@example.test";
        Map<String, String> login = Map.of("email", email, "password", "password123");
        call(null, null, post("/api/auth/register"),
                Map.of("email", email, "password", login.get("password"), "fullName", "عضو آزمایشی"))
                .andExpect(status().isOk());
        MockHttpSession session = (MockHttpSession) call(null, null, post("/api/auth/login"), login)
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
        long id = json(mvc.perform(get("/api/me").session(session)).andExpect(status().isOk()))
                .get("userId").asLong();
        return new User(new IamFacade.UserId(id), session);
    }

    private long addMember(School school, User user, String role) {
        return iam.createMembership(user.id(), school.id(), role);
    }

    private ResultActions call(User user, School school, AbstractMockHttpServletRequestBuilder<?> request, Object body) throws Exception {
        if (user != null) {
            request.session(user.session());
        }
        if (school != null) {
            request.header("X-School-ID", school.id());
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));
        }
        return mvc.perform(request.with(csrf()));
    }

    private long revision(ResultActions results) throws Exception {
        return json(results).get("revision").asLong();
    }

    private JsonNode json(ResultActions results) throws Exception {
        return mapper.readTree(results.andReturn().getResponse().getContentAsByteArray());
    }

    private record User(IamFacade.UserId id, MockHttpSession session) {}

    private record School(long id, String slug, User admin) {
        String adminApi() { return "/api/admin/schools/" + id; }
        String posts() { return adminApi() + "/school-posts"; }
        String feed() { return "/api/me/schools/" + id + "/school-posts"; }
        String entry() { return "/s/" + slug; }
    }
}
