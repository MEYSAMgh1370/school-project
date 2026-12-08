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
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class HomeworkFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    private final ObjectMapper jsonMapper = new ObjectMapper();

    @Test
    void teacherPublishesStudentRevisesAndReturnedFeedbackFreezesTheAnswer() throws Exception {
        School school = createSchool();
        User teacher = register("معلم کلاس");
        long classId = createTaughtClass(school, teacher, "پنجم الف");
        User student = register("دانش‌آموز یک");
        enroll(school, student, classId);
        User peer = register("دانش‌آموز دو");
        enroll(school, peer, classId);

        adminRequest(school, teacher, get(school.homework() + "/classes"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(classId));
        long assignmentId = createDraft(school, teacher, classId);
        String assignment = school.homework() + "/" + assignmentId;
        String submissions = assignment + "/submissions";

        adminRequest(school, teacher, get(school.homework()), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(assignmentId))
                .andExpect(jsonPath("$[0].publishedAt").doesNotExist());
        studentHomework(school, student).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        submit(school, student, assignmentId, "پاسخ پیش از انتشار").andExpect(status().isNotFound());

        adminRequest(school, teacher, put(assignment + "/publication"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publishedAt").isString());
        studentHomework(school, student).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].assignment.id").value(assignmentId))
                .andExpect(jsonPath("$[0].submission").doesNotExist());

        long submissionId = id(submit(school, student, assignmentId, "پاسخ اولیه")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(1)));
        long reviewedRevision = json(adminRequest(school, teacher, get(submissions), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].answer").value("پاسخ اولیه")))
                .get(0).get("revision").asLong();
        submit(school, student, assignmentId, "پاسخ ویرایش شده")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(submissionId))
                .andExpect(jsonPath("$.revision").value(2));

        String feedbackPath = submissions + "/" + submissionId + "/feedback";
        adminRequest(school, teacher, put(feedbackPath),
                Map.of("expectedRevision", reviewedRevision, "feedback", "بازخورد نسخهٔ قدیمی"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value(org.hamcrest.Matchers.endsWith("homework-submission-changed")));
        long latestRevision = json(adminRequest(school, teacher, get(submissions), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].studentName").value(student.name()))
                .andExpect(jsonPath("$[0].answer").value("پاسخ ویرایش شده"))
                .andExpect(jsonPath("$[0].returnedAt").doesNotExist()))
                .get(0).get("revision").asLong();

        adminRequest(school, teacher, put(feedbackPath), Map.of("feedback", "نسخه مشخص نیست"))
                .andExpect(status().isBadRequest());
        var feedback = Map.of("expectedRevision", latestRevision, "feedback", "راه‌حل درست است");
        String returnedAt = json(adminRequest(school, teacher, put(feedbackPath), feedback)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.returnedAt").isString())).get("returnedAt").asText();
        adminRequest(school, teacher, put(feedbackPath), feedback)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.returnedAt").value(returnedAt));
        studentHomework(school, student).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].submission.feedback").value("راه‌حل درست است"));
        studentHomework(school, peer).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].assignment.id").value(assignmentId))
                .andExpect(jsonPath("$[0].submission").doesNotExist());
        submit(school, student, assignmentId, "تغییر بعد از بازخورد").andExpect(status().isConflict());
        studentHomework(school, student).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].submission.answer").value("پاسخ ویرایش شده"));
    }

    @Test
    void approvalQueuePublishesTheReviewedRevisionAndPreservesDecisionHistory() throws Exception {
        School school = createSchool();
        User teacher = register("معلم نویسنده");
        User deputy = register("معاون آموزشی");
        long classId = createTaughtClass(school, teacher, "پنجم الف");
        User student = register("دانش‌آموز کلاس");
        enroll(school, student, classId);
        long assignmentId = createDraft(school, teacher, classId);
        String assignment = school.homework() + "/" + assignmentId;
        String queue = school.approvals();

        adminRequest(school, teacher, get(school.homework() + "/publication-policy"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.required").value(false));
        adminRequest(school, teacher, put(school.adminApi() + "/settings/homework-approval"), Map.of("required", true))
                .andExpect(status().isForbidden());
        setApprovalRequired(school, true);
        adminRequest(school, school.admin(), get(school.adminApi() + "/settings"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.homeworkApprovalRequired").value(true));
        adminRequest(school, teacher, put(assignment + "/publication"), null).andExpect(status().isConflict());
        adminRequest(school, teacher, get(queue), null).andExpect(status().isForbidden());
        grantReviewerRole(school, teacher, deputy);
        request(deputy, get("/approval-queue"), null).andExpect(status().isOk()).andExpect(view().name("approval-queue"));

        long first = json(adminRequest(school, teacher, put(assignment + "/review"), Map.of())
                .andExpect(status().isOk()).andExpect(jsonPath("$.reviewStatus").value("PENDING")))
                .get("reviewId").asLong();
        studentHomework(school, student).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        submit(school, student, assignmentId, "پاسخ قبل از تأیید").andExpect(status().isNotFound());
        adminRequest(school, deputy, get(queue), null).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].id").value(first));
        decide(school, teacher, first, "APPROVED", "").andExpect(status().isForbidden());
        decide(school, deputy, first, "CHANGES_REQUESTED", " ").andExpect(status().isBadRequest());
        decide(school, deputy, first, "CHANGES_REQUESTED", "شرح تمرین را دقیق‌تر کنید.")
                .andExpect(status().isOk()).andExpect(jsonPath("$.reviewerName").value(deputy.name()));

        setApprovalRequired(school, false);
        adminRequest(school, teacher, put(assignment + "/publication"), null).andExpect(status().isConflict());
        adminRequest(school, teacher, get(assignment + "/reviews"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].note").value("شرح تمرین را دقیق‌تر کنید."));
        long second = json(adminRequest(school, teacher, put(assignment + "/review"), Map.of(
                "previousReviewId", first, "title", "تمرین ویرایش‌شده", "instructions", "راه‌حل و دلیل آن را بنویسید.",
                "dueAt", futureDue().toString())).andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("PENDING"))).get("reviewId").asLong();
        assertThat(second).isNotEqualTo(first);
        decide(school, school.admin(), first, "APPROVED", "").andExpect(status().isConflict());
        studentHomework(school, student).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));

        String decidedAt = json(decide(school, school.admin(), second, "APPROVED", "آمادهٔ انتشار است.")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"))).get("decidedAt").asText();
        decide(school, school.admin(), second, "APPROVED", "آمادهٔ انتشار است.")
                .andExpect(status().isOk()).andExpect(jsonPath("$.decidedAt").value(decidedAt));
        adminRequest(school, deputy, get(queue), null).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        adminRequest(school, deputy, get(queue).param("history", "true"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].title").value("تمرین ویرایش‌شده"))
                .andExpect(jsonPath("$[1].title").value("تمرین ریاضی"));
        studentHomework(school, student).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].assignment.title").value("تمرین ویرایش‌شده"))
                .andExpect(jsonPath("$[0].assignment.reviewStatus").doesNotExist());
    }

    @Test
    void rejectedHomeworkStaysPrivateAndTheQueueIsSchoolScoped() throws Exception {
        School school = createSchool();
        School otherSchool = createSchool();
        User teacher = register("معلم نویسنده");
        long classId = createTaughtClass(school, teacher, "پنجم الف");
        User student = register("دانش‌آموز کلاس");
        enroll(school, student, classId);
        setApprovalRequired(school, true);
        long assignmentId = createDraft(school, teacher, classId);
        String assignment = school.homework() + "/" + assignmentId;
        long reviewId = json(adminRequest(school, teacher, put(assignment + "/review"), Map.of())
                .andExpect(status().isOk())).get("reviewId").asLong();

        adminRequest(otherSchool, otherSchool.admin(), get(otherSchool.approvals()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        decide(otherSchool, otherSchool.admin(), reviewId, "APPROVED", "").andExpect(status().isNotFound());
        adminRequest(school, school.admin(), get(otherSchool.approvals()), null).andExpect(status().isBadRequest());

        // Move the deadline into the past without making the test wait for it to expire.
        assertThat(jdbc.update("""
                update academic.homework_assignments set due_at = current_timestamp - interval '1 day'
                where school_id = ? and id = ?
                """, school.id(), assignmentId)).isEqualTo(1);
        assertThat(jdbc.update("""
                update academic.homework_reviews set submitted_at = current_timestamp - interval '2 days',
                    due_at = current_timestamp - interval '1 day'
                where school_id = ? and id = ?
                """, school.id(), reviewId)).isEqualTo(1);
        decide(school, school.admin(), reviewId, "APPROVED", "").andExpect(status().isConflict());
        adminRequest(school, school.admin(), get(school.approvals()), null).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PENDING"));
        decide(school, school.admin(), reviewId, "REJECTED", "").andExpect(status().isBadRequest());
        decide(school, school.admin(), reviewId, "REJECTED", "تکلیف برای این پایه مناسب نیست.")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REJECTED"));
        adminRequest(school, teacher, put(assignment + "/review"), Map.of(
                "previousReviewId", reviewId, "title", "تمرین تازه", "instructions", "شرح تازه",
                "dueAt", futureDue().toString())).andExpect(status().isConflict());
        setApprovalRequired(school, false);
        adminRequest(school, teacher, put(assignment + "/publication"), null).andExpect(status().isConflict());
        adminRequest(school, teacher, get(assignment + "/reviews"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].note").value("تکلیف برای این پایه مناسب نیست."));
        studentHomework(school, student).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void homeworkIsScopedToTheAuthorCurrentClassAndSchool() throws Exception {
        School school = createSchool();
        School otherSchool = createSchool();
        User teacher = register("معلم نویسنده");
        User otherTeacher = register("معلم کلاس دیگر");
        long target = createTaughtClass(school, teacher, "پنجم الف");
        long outside = createTaughtClass(school, otherTeacher, "پنجم ب");
        long foreign = createTaughtClass(otherSchool, otherTeacher, "پنجم ج");
        User student = register("دانش‌آموز کلاس");
        enroll(school, student, target);
        User otherStudent = register("دانش‌آموز کلاس دیگر");
        enroll(school, otherStudent, outside);
        enroll(otherSchool, student, foreign);

        long assignmentId = createDraft(school, teacher, target);
        String assignment = school.homework() + "/" + assignmentId;
        adminRequest(school, otherTeacher, get(school.homework()), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        adminRequest(school, otherTeacher, put(assignment + "/publication"), null)
                .andExpect(status().isNotFound());
        adminRequest(school, teacher, post(school.homework()), draft(outside, futureDue()))
                .andExpect(status().isNotFound());
        adminRequest(otherSchool, otherTeacher, post(otherSchool.homework()), draft(target, futureDue()))
                .andExpect(status().isNotFound());
        adminRequest(school, teacher, get(otherSchool.homework()), null).andExpect(status().isBadRequest());
        adminRequest(school, teacher, put(assignment + "/publication"), null).andExpect(status().isOk());

        studentHomework(school, otherStudent).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        submit(school, otherStudent, assignmentId, "پاسخ از کلاس دیگر").andExpect(status().isNotFound());
        studentHomework(otherSchool, student).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        submit(otherSchool, student, assignmentId, "پاسخ از مدرسه دیگر").andExpect(status().isNotFound());
        studentHomework(school, otherTeacher).andExpect(status().isForbidden());
        adminRequest(school, student, get(school.homework()), null).andExpect(status().isForbidden());
        User guardian = register("ولی دانش‌آموز کلاس");
        long guardianId = addMember(school, guardian, "PARENT");
        long studentId = enroll(school, student, target);
        adminRequest(school, school.admin(), post(school.adminApi() + "/students/" + studentId + "/guardians"),
                Map.of("guardianUserId", guardianId)).andExpect(status().isOk());
        studentHomework(school, guardian).andExpect(status().isForbidden());
        submit(school, guardian, assignmentId, "پاسخ از حساب ولی").andExpect(status().isForbidden());

        long submissionId = id(submit(school, student, assignmentId, "پاسخ پیش از انتقال")
                .andExpect(status().isOk()));
        adminRequest(school, otherTeacher, get(assignment + "/submissions"), null)
                .andExpect(status().isNotFound());
        adminRequest(otherSchool, otherTeacher, get(otherSchool.homework() + "/" + assignmentId + "/submissions"), null)
                .andExpect(status().isNotFound());

        enroll(school, student, outside);
        studentHomework(school, student).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        submit(school, student, assignmentId, "پاسخ پس از انتقال").andExpect(status().isNotFound());
        adminRequest(school, teacher, get(assignment + "/submissions"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(submissionId));

        enroll(school, otherStudent, target);
        studentHomework(school, otherStudent).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].assignment.id").value(assignmentId))
                .andExpect(jsonPath("$[0].submission").doesNotExist());
    }

    @Test
    void timetableTeacherCanAssignToTheClassAndCannotReturnAnotherTeachersSubmission() throws Exception {
        School school = createSchool();
        User teacher = register("معلم مسئول کلاس");
        long classId = createTaughtClass(school, teacher, "پنجم الف");
        User scheduledTeacher = register("معلم برنامه کلاسی");
        long scheduledTeacherId = addMember(school, scheduledTeacher, "TEACHER");
        assignTimetablePeriod(school, classId, scheduledTeacherId);

        adminRequest(school, scheduledTeacher, get(school.homework() + "/classes"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(classId));
        long scheduledAssignmentId = createDraft(school, scheduledTeacher, classId);
        String scheduledAssignment = school.homework() + "/" + scheduledAssignmentId;
        adminRequest(school, teacher, put(scheduledAssignment + "/publication"), null)
                .andExpect(status().isNotFound());
        adminRequest(school, scheduledTeacher, put(scheduledAssignment + "/publication"), null)
                .andExpect(status().isOk());

        User student = register("دانش‌آموز برنامه کلاسی");
        enroll(school, student, classId);
        long submissionId = id(submit(school, student, scheduledAssignmentId, "پاسخ به معلم برنامه کلاسی")
                .andExpect(status().isOk()));
        String feedback = scheduledAssignment + "/submissions/" + submissionId + "/feedback";
        adminRequest(school, teacher, put(feedback), Map.of("expectedRevision", 1, "feedback", "بازخورد از حساب معلم دیگر"))
                .andExpect(status().isNotFound());
        adminRequest(school, scheduledTeacher, put(feedback), Map.of("expectedRevision", 1, "feedback", "پاسخ بررسی شد"))
                .andExpect(status().isOk());
    }

    @Test
    void historicalTimetableDoesNotGrantHomeworkAccessAfterSchoolSelectsCurrentYear() throws Exception {
        School school = createSchool();
        User lead = register("معلم مسئول کلاس");
        long classId = createTaughtClass(school, lead, "پنجم الف");
        User timetableTeacher = register("معلم برنامه کلاسی");
        long teacherId = addMember(school, timetableTeacher, "TEACHER");

        String historicalYear = "1404-1405";
        String currentYear = "1405-1406";
        assignTimetablePeriod(school, classId, teacherId, historicalYear);
        long draftId = createDraft(school, timetableTeacher, classId);

        long currentYearId = jdbc.queryForObject("select id from school.academic_years where code = ?", Long.class, currentYear);
        adminRequest(school, school.admin(), put(school.adminApi() + "/academic-year"),
                Map.of("academicYearId", currentYearId)).andExpect(status().isOk());

        String classes = school.homework() + "/classes";
        String publication = school.homework() + "/" + draftId + "/publication";
        adminRequest(school, timetableTeacher, get(classes), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        adminRequest(school, timetableTeacher, post(school.homework()), draft(classId, futureDue()))
                .andExpect(status().isNotFound());
        adminRequest(school, timetableTeacher, put(publication), null).andExpect(status().isNotFound());
        adminRequest(school, lead, get(classes), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(classId));

        assignTimetablePeriod(school, classId, teacherId, currentYear);
        adminRequest(school, timetableTeacher, get(classes), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(classId));
        adminRequest(school, timetableTeacher, put(publication), null).andExpect(status().isOk());
    }

    @Test
    void passedDeadlineClosesNewSubmissionsAndRevisionsWhileTheTeacherCanStillReturnFeedback() throws Exception {
        School school = createSchool();
        User teacher = register("معلم تکلیف مهلت‌دار");
        long classId = createTaughtClass(school, teacher, "پنجم الف");
        User student = register("دانش‌آموز به موقع");
        enroll(school, student, classId);
        User peer = register("دانش‌آموز دیرهنگام");
        enroll(school, peer, classId);

        adminRequest(school, teacher, post(school.homework()),
                Map.of("classId", classId, "title", "تمرین ریاضی", "instructions", "راه‌حل را بنویسید"))
                .andExpect(status().isBadRequest());
        long assignmentId = createDraft(school, teacher, classId);
        String assignment = school.homework() + "/" + assignmentId;
        adminRequest(school, teacher, put(assignment + "/publication"), null).andExpect(status().isOk());
        long submissionId = id(submit(school, student, assignmentId, "پاسخ به موقع")
                .andExpect(status().isOk()));

        // Place the published assignment on the other side of the deadline without waiting for the clock.
        assertThat(jdbc.update("""
                update academic.homework_assignments
                set published_at = current_timestamp - interval '2 days', due_at = current_timestamp - interval '1 day'
                where school_id = ? and id = ?
                """, school.id(), assignmentId)).isEqualTo(1);

        submit(school, peer, assignmentId, "پاسخ دیرهنگام").andExpect(status().isConflict());
        submit(school, student, assignmentId, "ویرایش دیرهنگام").andExpect(status().isConflict());
        adminRequest(school, teacher, put(assignment + "/submissions/" + submissionId + "/feedback"),
                Map.of("expectedRevision", 1, "feedback", "پاسخ بررسی شد"))
                .andExpect(status().isOk());
        studentHomework(school, student).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].submission.answer").value("پاسخ به موقع"))
                .andExpect(jsonPath("$[0].submission.feedback").value("پاسخ بررسی شد"));
    }

    private School createSchool() throws Exception {
        User admin = register("مدیر تکالیف");
        long schoolId = id(request(admin, post("/api/admin/schools"), Map.of(
                "name", "مدرسه تکالیف " + UUID.randomUUID(), "timezone", "Asia/Tehran",
                "locale", "fa-IR", "level", "ELEMENTARY")).andExpect(status().isOk()));
        return new School(schoolId, admin);
    }

    private long createTaughtClass(School school, User teacher, String name) throws Exception {
        long teacherId = addMember(school, teacher, "TEACHER");
        return id(adminRequest(school, school.admin(), post(school.adminApi() + "/classes"),
                Map.of("name", name, "teacherId", teacherId, "gradeLevel", 5)).andExpect(status().isOk()));
    }

    private long addMember(School school, User user, String role) throws Exception {
        return json(adminRequest(school, school.admin(), post(school.adminApi() + "/memberships"),
                Map.of("email", user.email(), "fullName", user.name(), "roleCode", role))
                .andExpect(status().isOk())).get("userId").asLong();
    }

    private void grantReviewerRole(School school, User teacher, User deputy) throws Exception {
        String code = "HOMEWORK_REVIEWER";
        adminRequest(school, school.admin(), post(school.adminApi() + "/roles"), Map.of(
                "code", code, "displayName", "بررسی‌کنندهٔ تکلیف", "permissionCodes", new String[]{"APPROVAL_QUEUE_MANAGE"}))
                .andExpect(status().isOk());
        addMember(school, teacher, code);
        addMember(school, deputy, code);
    }

    private void setApprovalRequired(School school, boolean required) throws Exception {
        adminRequest(school, school.admin(), put(school.adminApi() + "/settings/homework-approval"), Map.of("required", required))
                .andExpect(status().isOk()).andExpect(jsonPath("$").value(required));
    }

    private ResultActions decide(School school, User reviewer, long reviewId, String decision, String note) throws Exception {
        return adminRequest(school, reviewer, put(school.approvals() + "/" + reviewId + "/decision"),
                Map.of("decision", decision, "note", note));
    }

    private void assignTimetablePeriod(School school, long classId, long teacherId) throws Exception {
        String year = json(adminRequest(school, school.admin(), get(school.adminApi() + "/timetable/years"), null)
                .andExpect(status().isOk())).get("years").get(0).asText();
        assignTimetablePeriod(school, classId, teacherId, year);
    }

    private void assignTimetablePeriod(School school, long classId, long teacherId, String year) throws Exception {
        String timetable = school.adminApi() + "/timetable";
        long periodId = id(adminRequest(school, school.admin(), post(timetable + "/periods"),
                Map.of("academicYear", year, "label", "زنگ اول", "startTime", "08:00", "endTime", "08:45"))
                .andExpect(status().isOk()));
        long activityId = id(adminRequest(school, school.admin(), post(timetable + "/activities"),
                Map.of("name", "فعالیت کلاسی " + year)).andExpect(status().isOk()));
        adminRequest(school, school.admin(), put(timetable + "/classes/" + classId + "/entries"),
                Map.of("periodId", periodId, "weekday", "SAT", "activityId", activityId, "teacherUserId", teacherId))
                .andExpect(status().isOk());
    }

    private long enroll(School school, User student, long classId) throws Exception {
        return json(adminRequest(school, school.admin(), post(school.adminApi() + "/students"),
                Map.of("email", student.email(), "fullName", student.name(), "classId", classId))
                .andExpect(status().isOk())).get("studentId").asLong();
    }

    private long createDraft(School school, User teacher, long classId) throws Exception {
        return id(adminRequest(school, teacher, post(school.homework()), draft(classId, futureDue()))
                .andExpect(status().isCreated()));
    }

    private static Map<String, ?> draft(long classId, Instant due) {
        return Map.of("classId", classId, "title", "تمرین ریاضی", "instructions", "راه‌حل را بنویسید",
                "dueAt", due.toString());
    }

    private static Instant futureDue() {
        return Instant.now().plus(2, ChronoUnit.DAYS);
    }

    private ResultActions studentHomework(School school, User student) throws Exception {
        return request(student, get(school.myHomework()), null);
    }

    private ResultActions submit(School school, User student, long assignmentId, String answer) throws Exception {
        return request(student, put(school.myHomework() + "/" + assignmentId + "/submission"), Map.of("answer", answer));
    }

    private User register(String name) throws Exception {
        String email = "homework." + UUID.randomUUID() + "@roshdeandishe.test";
        String password = "password123";
        mockMvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of(
                                "email", email, "password", password, "fullName", name))))
                .andExpect(status().isOk());
        MockHttpSession session = (MockHttpSession) mockMvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
        assertThat(session).isNotNull();
        return new User(email, name, session);
    }

    private ResultActions adminRequest(School school, User actor, MockHttpServletRequestBuilder builder,
                                       Map<String, ?> body) throws Exception {
        return request(actor, builder.header("X-School-ID", school.id()), body);
    }

    private ResultActions request(User actor, MockHttpServletRequestBuilder builder, Map<String, ?> body) throws Exception {
        builder.session(actor.session()).with(csrf());
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(jsonMapper.writeValueAsString(body));
        }
        return mockMvc.perform(builder);
    }

    private long id(ResultActions result) throws Exception {
        return json(result).get("id").asLong();
    }

    private JsonNode json(ResultActions result) throws Exception {
        return jsonMapper.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private record School(long id, User admin) {
        String adminApi() {
            return "/api/admin/schools/" + id;
        }

        String homework() {
            return adminApi() + "/homework";
        }

        String approvals() {
            return adminApi() + "/homework-approvals";
        }

        String myHomework() {
            return "/api/me/schools/" + id + "/homework";
        }
    }

    private record User(String email, String name, MockHttpSession session) {
    }
}
