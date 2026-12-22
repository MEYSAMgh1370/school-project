package com.example.roshdeandishe;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class NotificationInboxFlowIntegrationTest {

    private static final String INBOX = "/api/me/schools/1/notifications";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    private final ObjectMapper json = new ObjectMapper();
    private Long eventId;

    @AfterEach
    void cleanUp() {
        if (eventId != null) {
            jdbc.update("delete from bale.notification_reads where item_key like ?", "EVENT-" + eventId + "-%");
            jdbc.update("delete from school.calendar_entries where id = ?", eventId);
        }
    }

    @Test
    void receiptsAreIdempotentAndBoundToAccountSchoolAndDeadline() throws Exception {
        MockHttpSession admin = login();
        mvc.perform(get("/notifications").session(admin))
                .andExpect(status().isOk()).andExpect(view().name("notifications"));
        LocalDate day = LocalDate.now(ZoneId.of("Asia/Tehran")).plusDays(1);
        eventId = jdbc.queryForObject("""
                insert into school.calendar_entries (school_id, day, kind, title, remind_days_before)
                values (1, ?, 'EVENT', 'Inbox integration test', 5) returning id
                """, Long.class, day);
        String key = "EVENT-" + eventId + "-" + day;
        assertThat(eventIsRead(admin, key)).isFalse();
        mvc.perform(get(INBOX + "/{key}", key).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Inbox integration test"))
                .andExpect(jsonPath("$.dueDate").value(day.toString()))
                .andExpect(jsonPath("$.href").value("/notifications?event=" + key));

        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> markRead(admin, key));
            var second = workers.submit(() -> markRead(admin, key));
            first.get();
            second.get();
        }
        assertThat(eventIsRead(admin, key)).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from bale.notification_reads where item_key = ?",
                Integer.class, key)).isEqualTo(1);

        mvc.perform(get("/api/me/schools/999999/notifications").session(admin)).andExpect(status().is4xxClientError());
        mvc.perform(get("/api/me/schools/999999/notifications/{key}", key).session(admin))
                .andExpect(status().is4xxClientError());
        mvc.perform(put(INBOX + "/{key}/read", key + "-unknown").session(admin).with(csrf()))
                .andExpect(status().isNotFound());

        jdbc.update("update school.calendar_entries set day = ? where id = ?", day.plusDays(1), eventId);
        assertThat(eventIsRead(admin, "EVENT-" + eventId + "-" + day.plusDays(1))).isFalse();
        mvc.perform(get(INBOX + "/{key}", key).session(admin)).andExpect(status().isNotFound());
        mvc.perform(put(INBOX + "/{key}/read", key).session(admin).with(csrf())).andExpect(status().isNotFound());
    }

    private Void markRead(MockHttpSession session, String key) throws Exception {
        mvc.perform(put(INBOX + "/{key}/read", key).session(session).with(csrf())).andExpect(status().isNoContent());
        return null;
    }

    private boolean eventIsRead(MockHttpSession session, String key) throws Exception {
        var response = mvc.perform(get(INBOX).param("size", "50").session(session))
                .andExpect(status().isOk()).andReturn().getResponse();
        for (var item : json.readTree(response.getContentAsString()).path("items")) {
            if (key.equals(item.path("key").asText())) {
                return item.path("read").asBoolean();
            }
        }
        throw new AssertionError("Missing notification " + key);
    }

    private MockHttpSession login() throws Exception {
        var result = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@roshdeandishe.test","password":"password"}
                                """)).andExpect(status().isOk()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
